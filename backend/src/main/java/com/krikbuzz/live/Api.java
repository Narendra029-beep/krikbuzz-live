package com.krikbuzz.live;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class Api {
  final MatchService matches;
  final FanService fans;
  final RateLimiter rates;
  final AiService ai;
  final JdbcTemplate db;
  final Json json;

  public Api(
      MatchService matches,
      FanService fans,
      RateLimiter rates,
      AiService ai,
      JdbcTemplate db,
      Json json) {
    this.matches = matches;
    this.fans = fans;
    this.rates = rates;
    this.ai = ai;
    this.db = db;
    this.json = json;
  }

  @GetMapping("/health")
  Map<String, String> health() {
    return Map.of("status", "ok");
  }

  @GetMapping("/matches")
  List<Map<String, Object>> matches() {
    return List.of(matches.snapshot("demo"));
  }

  @GetMapping("/matches/{id}")
  Map<String, Object> match(@PathVariable String id) {
    return matches.snapshot(id);
  }

  @GetMapping("/matches/{id}/scorecard")
  @org.springframework.transaction.annotation.Transactional(
      readOnly = true,
      isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
  Map<String, Object> scorecard(@PathVariable String id) {
    Map<String, Object> current = matches.snapshot(id);
    long cycle = ((Number) current.get("cycleId")).longValue();
    Map<Integer, Object> innings = new TreeMap<>();
    List<String> payloads = db.query(
        "SELECT payload FROM balls WHERE match_id=? AND cycle_id=? AND seq IN "
            + "(SELECT MAX(seq) FROM balls WHERE match_id=? AND cycle_id=? GROUP BY innings) "
            + "ORDER BY innings", (row, n) -> row.getString(1), id, cycle, id, cycle);
    for (String payload : payloads) {
      @SuppressWarnings("unchecked")
      Map<String, Object> ball = json.read(payload, Map.class);
      Object snapshot = ball.get("snapshot");
      if (snapshot instanceof Map<?, ?>) {
        innings.put(((Number) ball.get("innings")).intValue(), snapshot);
      }
    }
    innings.put(((Number) current.get("innings")).intValue(), current);
    return Map.of("cycleId", cycle, "innings", new ArrayList<>(innings.values()));
  }

  @GetMapping("/matches/{id}/balls")
  Map<String, Object> balls(@PathVariable String id, @RequestParam(defaultValue = "0") long since) {
    return Map.of("balls", matches.balls(id, since));
  }

  @GetMapping("/matches/{id}/leaderboard")
  List<Map<String, Object>> leaderboard(@PathVariable String id) {
    Cricket.State s = matches.state(id, false);
    return matches.leaderboard(s.cycleId);
  }

  @PostMapping("/matches/{id}/predictions")
  @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
  Map<String, Object> predict(
      @PathVariable String id, @Valid @RequestBody Prediction body, Authentication user) {
    return fans.predict(id, (User) user.getPrincipal(), body.innings(), body.over(), body.bucket());
  }

  @GetMapping("/matches/{id}/predictions")
  Map<String, Object> predictions(@PathVariable String id, Authentication user) {
    if (user == null) throw new ApiError(401, "Authentication required.");
    return Map.of("predictions", fans.predictions(id, (User) user.getPrincipal()));
  }

  @GetMapping("/matches/{id}/chat")
  Map<String, Object> chat(@PathVariable String id) {
    return Map.of("messages", fans.chat(id));
  }

  @PostMapping("/matches/{id}/chat")
  @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
  Map<String, Object> chat(
      @PathVariable String id, @Valid @RequestBody Chat body, Authentication user) {
    matches.require(id);
    User fan = (User) user.getPrincipal();
    rates.check("chat:" + fan.id, 5, 10);
    String text = body.text().trim();
    fans.moderate(text);
    return fans.saveChat(id, fan, text);
  }

  @PostMapping("/matches/{id}/ask")
  Map<String, Object> ask(
      @PathVariable String id, @Valid @RequestBody Question body, HttpServletRequest request) {
    matches.require(id);
    rates.check("ask:" + request.getRemoteAddr(), 15, 60);
    return ai.ask(id, body.question());
  }

  @PostMapping("/matches/{id}/simulate")
  Map<String, Object> simulate(@PathVariable String id) {
    matches.require(id);
    return matches.tick(true);
  }

  @GetMapping("/matches/{id}/summaries")
  Map<String, Object> summaries(@PathVariable String id) {
    Cricket.State s = matches.state(id, false);
    return Map.of(
        "summaries",
        db.query(
            "SELECT payload FROM innings_summaries WHERE cycle_id=? ORDER BY innings",
            (r, n) -> json.read(r.getString(1), Map.class),
            s.cycleId));
  }

  public record Prediction(
      @Min(1) @Max(2) int innings, @Min(1) @Max(20) int over, @NotBlank String bucket) {}

  public record Chat(@NotBlank @Size(max = 500) String text) {}

  public record Question(@NotBlank @Size(max = 500) String question) {}
}

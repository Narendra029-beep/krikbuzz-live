package com.krikbuzz.live;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MatchService {
  final JdbcTemplate db;
  final Json json;
  final Random random = new java.security.SecureRandom();

  @Value("${app.delivery-ms}")
  long interval;

  public MatchService(JdbcTemplate db, Json json) {
    this.db = db;
    this.json = json;
  }

  @EventListener(ApplicationReadyEvent.class)
  @Transactional
  public void initialize() {
    db.queryForObject("SELECT id FROM rate_locks WHERE id='global' FOR UPDATE", String.class);
    if (db.queryForObject("SELECT COUNT(*) FROM matches WHERE id='demo'", Integer.class) == 0) {
      Cricket.State s = new Cricket.State();
      db.update(
          "INSERT INTO matches(id,seq,cycle_id,state,next_delivery_at) VALUES('demo',0,1,?,?)",
          json.write(s),
          Timestamp.from(Instant.now()));
      db.update(
          "INSERT INTO match_cycles(id,match_id,started_at) VALUES(1,'demo',?)",
          Timestamp.from(Instant.now()));
    }
    if (db.queryForObject("SELECT COUNT(*) FROM players", Integer.class) == 0) {
      for (int t = 0; t < 2; t++)
        for (int i = 0; i < 11; i++)
          db.update(
              "INSERT INTO players VALUES(?,?,?,?)",
              UUID.randomUUID().toString(),
              t == 0 ? "harbour" : "deccan",
              Cricket.ROSTERS[t][i],
              i + 1);
    }
  }

  public void require(String id) {
    if (!"demo".equals(id)) throw new ApiError(404, "Match not found.");
  }

  public Cricket.State state(String id, boolean lock) {
    require(id);
    List<String> values =
        db.query(
            "SELECT state FROM matches WHERE id=?" + (lock ? " FOR UPDATE" : ""),
            (r, n) -> r.getString(1),
            id);
    if (values.isEmpty()) throw new ApiError(503, "Match is starting. Please retry.");
    return json.read(values.getFirst(), Cricket.State.class);
  }

  public Map<String, Object> snapshot(Cricket.State state) {
    @SuppressWarnings("unchecked")
    Map<String, Object> map = json.mapper.convertValue(state, Map.class);
    int current = state.getOver();
    boolean started =
        db.queryForObject(
                "SELECT COUNT(*) FROM balls WHERE cycle_id=? AND innings=? AND over_number=?",
                Integer.class,
                state.cycleId,
                state.innings,
                current)
            > 0;
    int eligible = current + (started ? 1 : 0);
    map.put(
        "eligiblePrediction",
        eligible > 20 || state.inningsEnded
            ? null
            : Map.of("innings", state.innings, "over", eligible));
    return map;
  }

  @Transactional(
      readOnly = true,
      isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
  public Map<String, Object> snapshot(String id) {
    return snapshot(state(id, false));
  }

  @Transactional
  public Map<String, Object> tick(boolean force) {
    Cricket.State s = state("demo", true);
    Instant due =
        db.queryForObject(
            "SELECT next_delivery_at FROM matches WHERE id='demo'",
            (r, n) -> r.getTimestamp(1).toInstant());
    if (!force && due.isAfter(Instant.now())) return null;
    if (s.inningsEnded) {
      boolean newCycle = s.innings == 2;
      Cricket.nextInnings(s);
      if (newCycle)
        db.update(
            "INSERT INTO match_cycles(id,match_id,started_at) VALUES(?,'demo',?)",
            s.cycleId,
            Timestamp.from(Instant.now()));
      event(
          Map.of(
              "type",
              newCycle ? "match_start" : "innings_start",
              "cycleId",
              s.cycleId,
              "innings",
              s.innings));
    }
    Map<String, Object> ball = Cricket.apply(s, Cricket.random(random));
    int over = ((Number) ball.get("over")).intValue();
    // All writes share the stream row lock. It is the leader election and commit order.
    db.update(
        "INSERT INTO"
            + " balls(match_id,seq,cycle_id,innings,over_number,delivery,legal_balls,batter,bowler,runs,extras,extra_type,wicket,team_total,payload,created_at)"
            + " VALUES('demo',?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
        s.seq,
        s.cycleId,
        s.innings,
        over,
        ball.get("delivery"),
        s.legalBalls,
        ball.get("striker"),
        ball.get("bowler"),
        ball.get("runs"),
        ball.get("extras"),
        ball.get("extraType"),
        ball.get("wicket"),
        s.totalRuns,
        "{}",
        Timestamp.from(Instant.parse(s.timestamp)));
    if ((s.legalBalls % 6 == 0
            && !"WD".equals(ball.get("extraType"))
            && !"NB".equals(ball.get("extraType")))
        || s.inningsEnded) {
      score(s.cycleId, s.innings, over, s.overRuns);
      s.overRuns = 0;
    }
    ball.put("snapshot", snapshot(s));
    db.update(
        "UPDATE balls SET payload=? WHERE match_id='demo' AND seq=?", json.write(ball), s.seq);
    db.update(
        "UPDATE matches SET seq=?,cycle_id=?,state=?,next_delivery_at=? WHERE id='demo'",
        s.seq,
        s.cycleId,
        json.write(s),
        Timestamp.from(Instant.now().plusMillis(Math.max(100, interval))));
    db.update(
        "INSERT INTO commentary_jobs VALUES('demo',?,0,?,'pending')",
        s.seq,
        Timestamp.from(Instant.now()));
    event(ball);
    if (s.inningsEnded) {
      Map<String, Object> summary = summary(s);
      db.update(
          "INSERT INTO innings_summaries VALUES(?,?,?)", s.cycleId, s.innings, json.write(summary));
      Map<String, Object> end = new LinkedHashMap<>(summary);
      end.put("type", "innings_end");
      event(end);
      db.update(
          "UPDATE predictions SET points=-1 WHERE cycle_id=? AND innings=? AND points IS NULL",
          s.cycleId,
          s.innings);
      if (s.matchEnded) {
        db.update("UPDATE match_cycles SET result=? WHERE id=?", s.result, s.cycleId);
        event(Map.of("type", "match_end", "cycleId", s.cycleId, "result", s.result));
      }
    }
    return ball;
  }

  Map<String, Object> summary(Cricket.State s) {
    Cricket.Batter top = s.batters.stream().max(Comparator.comparingInt(b -> b.runs)).orElseThrow();
    Cricket.Bowler best =
        s.bowlers.stream().max(Comparator.comparingInt(b -> b.wickets)).orElseThrow();
    List<String> topBatters = s.batters.stream().filter(b -> b.runs == top.runs)
        .map(b -> b.name).sorted().toList();
    List<String> topBowlers = s.bowlers.stream().filter(b -> b.wickets == best.wickets)
        .map(b -> b.name).sorted().toList();
    String battingHighlight = top.runs == 0 ? "No batter scored a run."
        : topBatters.size() == 1 ? top.name + " top scored with " + top.runs + " runs."
        : String.join(", ", topBatters) + " shared the leading score of " + top.runs + " runs.";
    String bowlingHighlight = best.wickets == 0 ? "No bowler took a wicket."
        : topBowlers.size() == 1 ? best.name + " took " + best.wickets + " wickets."
        : String.join(", ", topBowlers) + " shared the bowling lead with " + best.wickets + " wickets each.";
    List<String> highlights =
        List.of(
            s.getBattingTeam()
                + " finished on "
                + s.totalRuns
                + "/"
                + s.wickets
                + " from "
                + s.getOvers()
                + " overs.",
            battingHighlight,
            bowlingHighlight);
    return Map.of(
        "cycleId",
        s.cycleId,
        "innings",
        s.innings,
        "text",
        String.join(" ", highlights),
        "highlights",
        highlights,
        "source",
        "deterministic");
  }

  public void event(Object event) {
    db.queryForObject("SELECT id FROM matches WHERE id='demo' FOR UPDATE", String.class);
    db.update(
        "INSERT INTO event_outbox(match_id,payload,created_at) VALUES('demo',?,?)",
        json.write(event),
        Timestamp.from(Instant.now()));
  }

  void score(long cycle, int innings, int over, int runs) {
    String actual = Cricket.bucket(runs);
    List<Map<String, Object>> rows =
        db.queryForList(
            "SELECT id,bucket,user_id FROM predictions WHERE cycle_id=? AND innings=? AND"
                + " over_number=? AND points IS NULL",
            cycle,
            innings,
            over);
    for (Map<String, Object> row : rows) {
      int points = Cricket.points(row.get("bucket").toString(), actual);
      int updated =
          db.update(
              "UPDATE predictions SET points=?,actual_bucket=? WHERE id=? AND points IS NULL",
              points,
              actual,
              row.get("id"));
      if (updated > 0)
        event(
            Map.of(
                "type",
                "prediction_result",
                "userId",
                row.get("user_id"),
                "predictionId",
                row.get("id"),
                "points",
                points,
                "actualBucket",
                actual));
    }
    if (!rows.isEmpty()) event(Map.of("type", "leaderboard", "leaderboard", leaderboard(cycle)));
  }

  public List<Map<String, Object>> leaderboard(long cycle) {
    List<Map<String, Object>> result = new ArrayList<>();
    List<Map<String, Object>> rows =
        db.queryForList(
            "SELECT u.id,u.name,SUM(CASE WHEN p.points>0 THEN p.points ELSE 0 END) AS"
                + " total_points,SUM(CASE WHEN p.points=10 THEN 1 ELSE 0 END) AS"
                + " correct_predictions,SUM(CASE WHEN p.points>=0 THEN 1 ELSE 0 END) AS"
                + " total_predictions FROM predictions p JOIN users u ON u.id=p.user_id WHERE"
                + " p.cycle_id=? GROUP BY u.id,u.name ORDER BY total_points"
                + " DESC,correct_predictions DESC,u.name ASC,u.id ASC",
            cycle);
    int rank = 1;
    for (Map<String, Object> r : rows) {
      int total = ((Number) r.get("total_predictions")).intValue(),
          correct = ((Number) r.get("correct_predictions")).intValue();
      result.add(
          Map.of(
              "rank",
              rank++,
              "userId",
              r.get("id"),
              "name",
              r.get("name"),
              "totalPoints",
              r.get("total_points"),
              "correctPredictions",
              correct,
              "totalPredictions",
              total,
              "accuracy",
              total == 0 ? 0 : Cricket.round(correct * 100.0 / total)));
    }
    return result;
  }

  @SuppressWarnings("unchecked")
  public List<Map<String, Object>> balls(String id, long since) {
    require(id);
    if (since < 0) throw new ApiError(400, "Sequence must be non-negative.");
    return db.query(
        "SELECT payload FROM balls WHERE match_id=? AND seq>? ORDER BY seq",
        (r, n) -> json.read(r.getString(1), Map.class),
        id,
        since);
  }
}

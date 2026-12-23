package com.krikbuzz.live;

import java.net.*;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class GeminiProvider implements AiProvider {
  final Json json;
  final JdbcTemplate db;
  final TransactionTemplate tx;
  final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

  @Value("${app.ai.key}")
  String key;

  @Value("${app.ai.model}")
  String model;

  @Value("${APP_AI_DAILY_LIMIT:0}")
  int dailyLimit;

  final AtomicLong circuitUntil = new AtomicLong();

  public GeminiProvider(Json json, JdbcTemplate db, TransactionTemplate tx) {
    this.json = json;
    this.db = db;
    this.tx = new TransactionTemplate(java.util.Objects.requireNonNull(tx.getTransactionManager()));
    this.tx.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
  }

  public boolean available() {
    return !key.isBlank() && dailyLimit > 0 && System.currentTimeMillis() >= circuitUntil.get();
  }

  public Map<String, Object> structured(String instruction, Object data) {
    if (!available()) throw new ApiError(503, "AI is unavailable or its usage budget is disabled.");
    boolean budget =
        Boolean.TRUE.equals(
            tx.execute(status -> {
              db.queryForObject(
                  "SELECT id FROM rate_locks WHERE id='global' FOR UPDATE", String.class);
              String day = LocalDate.now(ZoneOffset.UTC).toString();
              List<Integer> counts =
                  db.query(
                      "SELECT requests FROM ai_budget WHERE budget_day=?", (r, n) -> r.getInt(1), day);
              if (!counts.isEmpty() && counts.getFirst() >= dailyLimit) return false;
              if (counts.isEmpty()) db.update("INSERT INTO ai_budget VALUES(?,1)", day);
              else db.update("UPDATE ai_budget SET requests=requests+1 WHERE budget_day=?", day);
              return true;
            }));
    if (!budget) throw new ApiError(503, "The daily AI request budget has been reached.");
    Object body =
        Map.of(
            "systemInstruction",
            Map.of("parts", List.of(Map.of("text", instruction))),
            "contents",
            List.of(Map.of("role", "user", "parts", List.of(Map.of("text", json.write(data))))),
            "generationConfig",
            Map.of(
                "responseMimeType",
                "application/json",
                "temperature",
                0.2,
                "maxOutputTokens",
                300));
    try {
      HttpRequest request =
          HttpRequest.newBuilder(
                  URI.create(
                      "https://generativelanguage.googleapis.com/v1beta/models/"
                          + model
                          + ":generateContent"))
              .timeout(Duration.ofSeconds(6))
              .header("Content-Type", "application/json")
              .header("x-goog-api-key", key)
              .POST(HttpRequest.BodyPublishers.ofString(json.write(body)))
              .build();
      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() != 200)
        throw new IllegalStateException("Provider returned " + response.statusCode());
      var root = json.mapper.readTree(response.body());
      String text =
          root.path("candidates")
              .path(0)
              .path("content")
              .path("parts")
              .path(0)
              .path("text")
              .asText();
      @SuppressWarnings("unchecked")
      Map<String, Object> result = json.read(text, Map.class);
      return result;
    } catch (Exception e) {
      circuitUntil.set(System.currentTimeMillis() + 30000);
      if (e instanceof InterruptedException) Thread.currentThread().interrupt();
      throw new ApiError(503, "AI is temporarily unavailable. Please retry later.");
    }
  }
}

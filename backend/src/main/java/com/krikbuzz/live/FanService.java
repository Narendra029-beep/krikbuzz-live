package com.krikbuzz.live;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FanService {
  final JdbcTemplate db;
  final MatchService matches;
  final AiService ai;

  public FanService(JdbcTemplate db, MatchService matches, AiService ai) {
    this.db = db;
    this.matches = matches;
    this.ai = ai;
  }

  @Transactional
  public Map<String, Object> predict(String id, User user, int innings, int over, String bucket) {
    if (!List.of("0-5", "6-10", "11+").contains(bucket)
        || innings < 1
        || innings > 2
        || over < 1
        || over > 20) throw new ApiError(400, "Invalid prediction innings, over or bucket.");
    Cricket.State s = matches.state(id, true);
    if (s.inningsEnded || innings != s.innings || over < s.getOver() || over > s.getOver() + 1)
      throw new ApiError(409, "That over is not open for predictions.");
    if (db.queryForObject(
            "SELECT COUNT(*) FROM balls WHERE cycle_id=? AND innings=? AND over_number=?",
            Integer.class,
            s.cycleId,
            innings,
            over)
        > 0) throw new ApiError(409, "This over has already started.");
    @SuppressWarnings("unchecked")
    Map<String, Object> eligible =
        (Map<String, Object>) matches.snapshot(s).get("eligiblePrediction");
    if (eligible == null || over != ((Number) eligible.get("over")).intValue())
      throw new ApiError(409, "Only the upcoming eligible over is open for predictions.");
    if (db.queryForObject(
            "SELECT COUNT(*) FROM predictions WHERE user_id=? AND cycle_id=? AND innings=? AND"
                + " over_number=?",
            Integer.class,
            user.id,
            s.cycleId,
            innings,
            over)
        > 0) throw new ApiError(409, "You have already predicted this over.");
    String predictionId = UUID.randomUUID().toString();
    db.update(
        "INSERT INTO"
            + " predictions(id,user_id,match_id,cycle_id,innings,over_number,bucket,created_at)"
            + " VALUES(?,?,?,?,?,?,?,?)",
        predictionId,
        user.id,
        id,
        s.cycleId,
        innings,
        over,
        bucket,
        Timestamp.from(Instant.now()));
    return Map.of(
        "id",
        predictionId,
        "innings",
        innings,
        "over",
        over,
        "bucket",
        bucket,
        "status",
        "pending");
  }

  public List<Map<String, Object>> predictions(String id, User user) {
    Cricket.State s = matches.state(id, false);
    return db.query(
        "SELECT id,innings,over_number,bucket,points,actual_bucket FROM predictions WHERE user_id=?"
            + " AND cycle_id=? ORDER BY innings,over_number",
        (r, n) -> {
          Map<String, Object> p = new LinkedHashMap<>();
          p.put("id", r.getString(1));
          p.put("innings", r.getInt(2));
          p.put("over", r.getInt(3));
          p.put("bucket", r.getString(4));
          Integer points = r.getObject(5, Integer.class);
          p.put("points", points);
          p.put("status", points == null ? "pending" : points < 0 ? "void" : "scored");
          p.put("actualBucket", r.getString(6));
          return p;
        },
        user.id,
        s.cycleId);
  }

  public List<Map<String, Object>> chat(String id) {
    matches.require(id);
    List<Map<String, Object>> messages =
        db.query(
            "SELECT c.id,c.user_id,u.name,c.text,c.created_at FROM chat_messages c JOIN users u ON"
                + " u.id=c.user_id WHERE c.match_id=? ORDER BY c.created_at DESC,c.id DESC LIMIT"
                + " 100",
            (r, n) ->
                Map.<String, Object>of(
                    "id",
                    r.getString(1),
                    "userId",
                    r.getString(2),
                    "name",
                    r.getString(3),
                    "text",
                    r.getString(4),
                    "timestamp",
                    r.getTimestamp(5).toInstant().toString()),
            id);
    Collections.reverse(messages);
    return messages;
  }

  // LLM calls happen before opening a write transaction and never on the delivery path.
  public void moderate(String text) {
    ai.moderate(text);
  }

  @Transactional
  public Map<String, Object> saveChat(String id, User user, String text) {
    matches.require(id);
    String chatId = UUID.randomUUID().toString(), timestamp = Instant.now().toString();
    db.update(
        "INSERT INTO chat_messages VALUES(?,?,?,?,?)",
        chatId,
        user.id,
        id,
        text,
        Timestamp.from(Instant.parse(timestamp)));
    Map<String, Object> message =
        Map.of(
            "id",
            chatId,
            "userId",
            user.id,
            "name",
            user.name,
            "text",
            text,
            "timestamp",
            timestamp);
    Map<String, Object> event = new LinkedHashMap<>(message);
    event.put("type", "chat");
    matches.event(event);
    return message;
  }
}

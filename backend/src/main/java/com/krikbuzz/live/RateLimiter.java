package com.krikbuzz.live;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RateLimiter {
  final JdbcTemplate db;

  public RateLimiter(JdbcTemplate db) {
    this.db = db;
  }

  /**
   * Database row locking makes rolling windows consistent across instances, including Redis
   * outages.
   */
  @Transactional
  public void check(String key, int maximum, int seconds) {
    db.queryForObject("SELECT id FROM rate_locks WHERE id='global' FOR UPDATE", String.class);
    if (db.queryForObject("SELECT COUNT(*) FROM rate_locks WHERE id=?", Integer.class, key) == 0)
      db.update("INSERT INTO rate_locks VALUES(?)", key);
    Instant now = Instant.now();
    db.update("DELETE FROM rate_hits WHERE created_at<?", Timestamp.from(now.minusSeconds(3600)));
    int count =
        db.queryForObject(
            "SELECT COUNT(*) FROM rate_hits WHERE key_id=? AND created_at>?",
            Integer.class,
            key,
            Timestamp.from(now.minusSeconds(seconds)));
    if (count >= maximum)
      throw new ApiError(429, "Too many requests. Please wait before trying again.");
    db.update(
        "INSERT INTO rate_hits VALUES(?,?,?)",
        UUID.randomUUID().toString(),
        key,
        Timestamp.from(now));
  }
}

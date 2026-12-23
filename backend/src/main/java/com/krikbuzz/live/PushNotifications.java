package com.krikbuzz.live;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import nl.martijndwars.webpush.Encoding;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.apache.http.util.EntityUtils;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;

/** Durable Web Push, isolated from simulation and score broadcasting. */
@Service
public class PushNotifications {
  final JdbcTemplate db;
  final Json json;
  final TransactionTemplate tx;
  final String publicKey;
  final PushService service;
  final HttpClient http =
      HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(3))
          .followRedirects(HttpClient.Redirect.NEVER)
          .build();

  public PushNotifications(
      JdbcTemplate db,
      Json json,
      TransactionTemplate tx,
      @Value("${VAPID_PUBLIC_KEY:}") String publicKey,
      @Value("${VAPID_PRIVATE_KEY:}") String privateKey,
      @Value("${VAPID_SUBJECT:mailto:operator@example.invalid}") String subject) {
    this.db = db;
    this.json = json;
    this.tx = tx;
    this.publicKey = publicKey;
    if (publicKey.isBlank() || privateKey.isBlank()) {
      service = null;
      return;
    }
    try {
      java.security.Security.addProvider(new BouncyCastleProvider());
      service = new PushService(publicKey, privateKey, subject);
    } catch (Exception e) {
      throw new IllegalArgumentException("Invalid VAPID configuration");
    }
  }

  public record Keys(
      @NotBlank @Size(max = 120) String p256dh, @NotBlank @Size(max = 40) String auth) {}

  public record Subscription(
      @NotBlank @Size(max = 2048) String endpoint, @Valid @NotNull Keys keys) {}

  public record Endpoint(@NotBlank @Size(max = 2048) String endpoint) {}

  static boolean allowedEndpoint(String endpoint) {
    try {
      URI u = URI.create(endpoint);
      String h = u.getHost();
      return "https".equals(u.getScheme())
          && u.getUserInfo() == null
          && (u.getPort() == -1 || u.getPort() == 443)
          && h != null
          && (h.equals("fcm.googleapis.com")
              || h.equals("updates.push.services.mozilla.com")
              || h.equals("web.push.apple.com")
              || h.endsWith(".notify.windows.com"));
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  static boolean validKeys(Keys keys) {
    try {
      byte[] p = Base64.getUrlDecoder().decode(keys.p256dh());
      return p.length == 65 && p[0] == 4 && Base64.getUrlDecoder().decode(keys.auth()).length == 16;
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  String subscribe(User user, Subscription request) {
    if (service == null)
      throw new ApiError(503, "Wicket alerts are not configured on this server.");
    if (!allowedEndpoint(request.endpoint()) || !validKeys(request.keys()))
      throw new ApiError(400, "Invalid browser push subscription.");
    return tx.execute(status -> {
      db.queryForObject("SELECT id FROM users WHERE id=? FOR UPDATE", String.class, user.id);
      List<String> existing =
          db.query(
              "SELECT id FROM push_subscriptions WHERE user_id=? AND endpoint=?",
              (r, n) -> r.getString(1),
              user.id,
              request.endpoint());
      if (!existing.isEmpty()) return existing.getFirst();
      if (db.queryForObject(
              "SELECT COUNT(*) FROM push_subscriptions WHERE user_id=?", Integer.class, user.id)
          >= 10)
        throw new ApiError(
            409, "Subscription limit reached. Disable alerts on an old device first.");
      String id = UUID.randomUUID().toString();
      Long seq = db.queryForObject("SELECT seq FROM matches WHERE id='demo'", Long.class);
      db.update(
          "INSERT INTO push_subscriptions(id,user_id,endpoint,p256dh,auth,created_at,last_seq)"
              + " VALUES(?,?,?,?,?,?,?)",
          id,
          user.id,
          request.endpoint(),
          request.keys().p256dh(),
          request.keys().auth(),
          Timestamp.from(Instant.now()),
          seq);
      return id;
    });
  }

  @Scheduled(fixedDelay = 2000, initialDelay = 5000)
  public void enqueue() {
    if (service == null) return;
    try {
      tx.executeWithoutResult(status -> {
        var subscriptions =
            db.queryForList(
                "SELECT id,last_seq FROM push_subscriptions ORDER BY id LIMIT 100 FOR UPDATE SKIP"
                    + " LOCKED");
        for (var sub : subscriptions) {
          String id = (String) sub.get("id");
          long cursor = ((Number) sub.get("last_seq")).longValue();
          var balls =
              db.queryForList(
                  "SELECT seq,payload,wicket FROM balls WHERE match_id='demo' AND seq>? ORDER BY"
                      + " seq LIMIT 100",
                  cursor);
          for (var ball : balls) {
            long seq = ((Number) ball.get("seq")).longValue();
            if (Boolean.TRUE.equals(ball.get("wicket"))) {
              @SuppressWarnings("unchecked")
              Map<String, Object> data = json.read((String) ball.get("payload"), Map.class);
              String payload =
                  json.write(
                      Map.of(
                          "title",
                          "Wicket! · Krikbuzz Live",
                          "body",
                          data.get("striker")
                              + " is out. "
                              + data.get("totalRuns")
                              + "/"
                              + data.get("wickets"),
                          "tag",
                          "demo-wicket-" + seq,
                          "url",
                          "/match/demo",
                          "seq",
                          seq));
              db.update(
                  "INSERT INTO push_jobs(subscription_id,seq,payload,available_at) VALUES(?,?,?,?)",
                  id,
                  seq,
                  payload,
                  Timestamp.from(Instant.now()));
            }
            cursor = seq;
          }
          db.update("UPDATE push_subscriptions SET last_seq=? WHERE id=?", cursor, id);
        }
      });
    } catch (org.springframework.dao.DataAccessException e) {
      logFailure("queue");
    }
  }

  @Scheduled(fixedDelay = 1000, initialDelay = 7000)
  public void sendPending() {
    if (service == null) return;
    try {
      tx.executeWithoutResult(status -> {
        var jobs =
            db.queryForList(
                "SELECT * FROM push_jobs WHERE status='pending' AND available_at<=? ORDER BY"
                    + " available_at LIMIT 1 FOR UPDATE SKIP LOCKED",
                Timestamp.from(Instant.now()));
        if (jobs.isEmpty()) return;
        var job = jobs.getFirst();
        String id = (String) job.get("subscription_id");
        long seq = ((Number) job.get("seq")).longValue();
        int attempts = ((Number) job.get("attempts")).intValue() + 1;
        var subscriptions = db.queryForList("SELECT * FROM push_subscriptions WHERE id=?", id);
        if (subscriptions.isEmpty()) return;
        var sub = subscriptions.getFirst();
        try {
          Notification notification =
              new Notification(
                  (String) sub.get("endpoint"),
                  (String) sub.get("p256dh"),
                  (String) sub.get("auth"),
                  ((String) job.get("payload")).getBytes(StandardCharsets.UTF_8));
          var post = service.preparePost(notification, Encoding.AES128GCM);
          var request = HttpRequest.newBuilder(post.getURI()).timeout(Duration.ofSeconds(5));
          for (var header : post.getAllHeaders())
            request.header(header.getName(), header.getValue());
          int code =
              http.send(
                      request
                          .POST(
                              HttpRequest.BodyPublishers.ofByteArray(
                                  EntityUtils.toByteArray(post.getEntity())))
                          .build(),
                      HttpResponse.BodyHandlers.discarding())
                  .statusCode();
          if (code == 404 || code == 410) {
            db.update("DELETE FROM push_subscriptions WHERE id=?", id);
            return;
          }
          if (code < 200 || code >= 300)
            throw new IllegalStateException("Push gateway rejected request");
          db.update(
              "UPDATE push_jobs SET status='sent',attempts=? WHERE subscription_id=? AND seq=?",
              attempts,
              id,
              seq);
        } catch (Exception e) {
          if (e instanceof InterruptedException) Thread.currentThread().interrupt();
          db.update(
              "UPDATE push_jobs SET status=?,attempts=?,available_at=? WHERE subscription_id=? AND"
                  + " seq=?",
              attempts >= 3 ? "failed" : "pending",
              attempts,
              Timestamp.from(Instant.now().plusSeconds(10L << attempts)),
              id,
              seq);
          logFailure("delivery");
        }
      });
    } catch (org.springframework.dao.DataAccessException e) {
      logFailure("storage");
    }
  }

  static void logFailure(String stage) {
    org.slf4j.LoggerFactory.getLogger(PushNotifications.class)
        .warn("Wicket push {} temporarily unavailable", stage);
  }

  @RestController
  @RequestMapping("/api/push")
  static class Controller {
    final PushNotifications push;

    Controller(PushNotifications push) {
      this.push = push;
    }

    @GetMapping("/key")
    Map<String, Object> key() {
      return Map.of("enabled", push.service != null, "publicKey", push.publicKey);
    }

    @PostMapping("/subscriptions")
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    Map<String, String> subscribe(
        Authentication authentication, @Valid @RequestBody Subscription request) {
      return Map.of("id", push.subscribe((User) authentication.getPrincipal(), request));
    }

    @DeleteMapping("/subscriptions")
    Map<String, Boolean> unsubscribe(
        Authentication authentication, @Valid @RequestBody Endpoint request) {
      push.db.update(
          "DELETE FROM push_subscriptions WHERE user_id=? AND endpoint=?",
          ((User) authentication.getPrincipal()).id,
          request.endpoint());
      return Map.of("ok", true);
    }
  }
}

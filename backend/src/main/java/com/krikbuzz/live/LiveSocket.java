package com.krikbuzz.live;

import java.net.URI;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

/** One ordered writer per connection. PostgreSQL is its durable, bounded-read queue. */
@Component
public class LiveSocket extends TextWebSocketHandler {
  final JdbcTemplate db;
  final MatchService matches;
  final Json json;
  final ExecutorService writers = Executors.newVirtualThreadPerTaskExecutor();
  final AtomicInteger clients = new AtomicInteger();
  final EventSignal signal;

  public LiveSocket(JdbcTemplate db, MatchService matches, Json json, EventSignal signal) {
    this.db = db;
    this.matches = matches;
    this.json = json;
    this.signal = signal;
  }

  @Override
  public void afterConnectionEstablished(WebSocketSession session) throws Exception {
    URI uri = session.getUri();
    var params = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
    String match = params.getFirst("matchId");
    String value = params.getFirst("since");
    long since;
    try {
      since = value == null ? 0 : Long.parseLong(value);
    } catch (NumberFormatException e) {
      session.close(CloseStatus.BAD_DATA);
      return;
    }
    if (!"demo".equals(match) || since < 0) {
      session.close(CloseStatus.POLICY_VIOLATION);
      return;
    }
    if (clients.incrementAndGet() > 1000) {
      clients.decrementAndGet();
      session.close(CloseStatus.POLICY_VIOLATION);
      return;
    }
    session.setTextMessageSizeLimit(1024);
    if (session
        instanceof
        org.springframework.web.socket.adapter.standard.StandardWebSocketSession standard) {
      jakarta.websocket.Session nativeSession = standard.getNativeSession();
      if (nativeSession != null)
        nativeSession
            .getUserProperties()
            .put("org.apache.tomcat.websocket.BLOCKING_SEND_TIMEOUT", 1000L);
    }
    long seq = since;
    writers.submit(() -> write(session, seq));
  }

  @SuppressWarnings("unchecked")
  void write(WebSocketSession session, long since) {
    try {
      // Read watermark first. A ball committed after it is safely merged and deduplicated.
      long cursor =
          db.queryForObject(
              "SELECT COALESCE(MAX(id),0) FROM event_outbox WHERE match_id='demo'", Long.class);
      long through = db.queryForObject("SELECT seq FROM matches WHERE id='demo'", Long.class);
      if (since > through) {
        session.sendMessage(
            new TextMessage(
                json.write(Map.of("type", "error", "error", "Sequence is ahead of this stream."))));
        return;
      }
      while (session.isOpen() && since < through) {
        List<Map<String, Object>> batch =
            db.query(
                "SELECT payload FROM balls WHERE match_id='demo' AND seq>? AND seq<=? ORDER BY seq"
                    + " LIMIT 128",
                (r, n) -> json.read(r.getString(1), Map.class),
                since,
                through);
        if (batch.isEmpty()) throw new IllegalStateException("Replay gap");
        for (Map<String, Object> ball : batch) {
          session.sendMessage(new TextMessage(json.write(ball)));
          since = ((Number) ball.get("seq")).longValue();
        }
      }
      long heartbeat = System.currentTimeMillis();
      while (session.isOpen()) {
        List<Map<String, Object>> events =
            db.queryForList(
                "SELECT id,payload FROM event_outbox WHERE match_id='demo' AND id>? ORDER BY id"
                    + " LIMIT 128",
                cursor);
        for (Map<String, Object> row : events) {
          Map<String, Object> event = json.read(row.get("payload").toString(), Map.class);
          if ("ball".equals(event.get("type"))) {
            long seq = ((Number) event.get("seq")).longValue();
            if (seq <= since) {
              cursor = ((Number) row.get("id")).longValue();
              continue;
            }
            if (seq != since + 1) throw new IllegalStateException("Live sequence gap");
            since = seq;
          }
          session.sendMessage(new TextMessage(json.write(event)));
          cursor = ((Number) row.get("id")).longValue();
        }
        if (System.currentTimeMillis() - heartbeat > 15000) {
          session.sendMessage(new PingMessage());
          heartbeat = System.currentTimeMillis();
        }
        if (events.size() < 128) signal.await();
      }
    } catch (Exception e) {
      if (e instanceof InterruptedException) Thread.currentThread().interrupt();
    } finally {
      clients.decrementAndGet();
      try {
        session.close(CloseStatus.GOING_AWAY);
      } catch (Exception ignored) {
      }
    }
  }

  @Override
  protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
    if (message.getPayloadLength() > 1024) session.close(CloseStatus.TOO_BIG_TO_PROCESS);
  }

  @jakarta.annotation.PreDestroy
  public void stop() {
    writers.shutdownNow();
  }

  @Configuration
  @EnableWebSocket
  static class SocketConfiguration implements WebSocketConfigurer {
    final LiveSocket handler;
    final String[] origins;

    SocketConfiguration(LiveSocket handler, @Value("${app.allowed-origins}") String origins) {
      this.handler = handler;
      this.origins = origins.split(",");
    }

    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
      registry.addHandler(handler, "/ws").setAllowedOrigins(origins);
    }
  }
}

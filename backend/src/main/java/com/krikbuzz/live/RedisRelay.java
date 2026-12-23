package com.krikbuzz.live;

import java.util.concurrent.atomic.AtomicLong;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Pub/Sub accelerates cross-instance awareness; durable socket reconciliation never depends on it.
 */
@Component
@ConditionalOnProperty(name = "app.redis-enabled", havingValue = "true")
public class RedisRelay {
  final StringRedisTemplate redis;
  final JdbcTemplate db;
  final AtomicLong lastPublished = new AtomicLong(), lastReceived = new AtomicLong();
  final EventSignal signal;

  public RedisRelay(StringRedisTemplate redis, JdbcTemplate db, EventSignal signal) {
    this.redis = redis;
    this.db = db;
    this.signal = signal;
  }

  @Bean
  RedisMessageListenerContainer redisListeners(RedisConnectionFactory factory) {
    RedisMessageListenerContainer container = new RedisMessageListenerContainer();
    container.setConnectionFactory(factory);
    container.addMessageListener(
        (message, pattern) -> {
          try {
            lastReceived.set(Long.parseLong(message.toString()));
            signal.pulse();
          } catch (NumberFormatException ignored) {
          }
        },
        new ChannelTopic("krikbuzz:events"));
    container.setRecoveryInterval(3000);
    return container;
  }

  @Scheduled(fixedDelay = 200, initialDelay = 3000)
  public void relay() {
    try {
      Long latest = db.queryForObject("SELECT COALESCE(MAX(id),0) FROM event_outbox", Long.class);
      if (latest != null && latest > lastPublished.get()) {
        redis.convertAndSend("krikbuzz:events", latest.toString());
        lastPublished.set(latest);
      }
    } catch (Exception ignored) {
      /* PostgreSQL polling remains authoritative. */
    }
  }
}

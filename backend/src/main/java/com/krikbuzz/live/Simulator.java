package com.krikbuzz.live;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class Simulator {
  final MatchService matches;

  @Value("${app.simulation-enabled}")
  boolean enabled;

  Simulator(MatchService matches) {
    this.matches = matches;
  }

  @Scheduled(fixedDelay = 200, initialDelay = 2500)
  public void run() {
    if (!enabled) return;
    try {
      matches.tick(false);
    } catch (Exception e) {
      org.slf4j.LoggerFactory.getLogger(getClass())
          .warn("Simulator unavailable: {}", e.getClass().getSimpleName());
    }
  }
}

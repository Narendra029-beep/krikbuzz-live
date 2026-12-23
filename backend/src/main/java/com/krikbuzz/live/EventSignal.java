package com.krikbuzz.live;

import org.springframework.stereotype.Component;

@Component
public class EventSignal {
  public synchronized void pulse() {
    notifyAll();
  }

  public synchronized void await() throws InterruptedException {
    wait(100);
  }
}

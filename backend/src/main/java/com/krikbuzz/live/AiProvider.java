package com.krikbuzz.live;

import java.util.Map;

/** Provider abstraction keeps model/network details outside match logic. */
public interface AiProvider {
  boolean available();

  Map<String, Object> structured(String instruction, Object data);
}

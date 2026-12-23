package com.krikbuzz.live;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Base64;
import org.junit.jupiter.api.Test;

class PushNotificationsTest {
  @Test
  void restrictsGatewaysToPreventServerSideRequests() {
    assertTrue(PushNotifications.allowedEndpoint("https://fcm.googleapis.com/fcm/send/token"));
    assertTrue(
        PushNotifications.allowedEndpoint(
            "https://updates.push.services.mozilla.com/wpush/v2/token"));
    for (String url :
        new String[] {
          "http://fcm.googleapis.com/a",
          "https://127.0.0.1/a",
          "https://169.254.169.254/a",
          "https://fcm.googleapis.com.evil.example/a",
          "https://fcm.googleapis.com:8443/a",
          "https://user@fcm.googleapis.com/a",
          "file:///etc/passwd"
        }) assertFalse(PushNotifications.allowedEndpoint(url), url);
  }

  @Test
  void validatesBrowserKeysBeforePersisting() {
    byte[] key = new byte[65];
    key[0] = 4;
    String publicKey = Base64.getUrlEncoder().withoutPadding().encodeToString(key);
    String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[16]);
    assertTrue(PushNotifications.validKeys(new PushNotifications.Keys(publicKey, secret)));
    assertFalse(PushNotifications.validKeys(new PushNotifications.Keys("bad", secret)));
    assertFalse(PushNotifications.validKeys(new PushNotifications.Keys(publicKey, "bad")));
  }
}

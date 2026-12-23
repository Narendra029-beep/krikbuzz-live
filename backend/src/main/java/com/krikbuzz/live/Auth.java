package com.krikbuzz.live;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Service
public class Auth {
  final Users users;
  final JdbcTemplate db;
  final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);
  final SecureRandom random = new SecureRandom();

  @Value("${app.token-hours}")
  int hours;

  @Value("${app.admin-email}")
  String adminEmail;

  @Value("${app.admin-password}")
  String adminPassword;

  public Auth(Users users, JdbcTemplate db) {
    this.users = users;
    this.db = db;
  }

  @EventListener(ApplicationReadyEvent.class)
  @Transactional
  public void bootstrap() {
    db.queryForObject("SELECT id FROM rate_locks WHERE id='global' FOR UPDATE", String.class);
    if (!adminEmail.isBlank()
        && !adminPassword.isBlank()
        && users.findByEmail(normalize(adminEmail)).isEmpty()) {
      if (adminPassword.length() < 12 || adminPassword.getBytes(StandardCharsets.UTF_8).length > 72)
        throw new IllegalStateException(
            "Admin password must contain at least 12 characters and at most 72 UTF-8 bytes");
      users.save(
          new User(
              UUID.randomUUID().toString(),
              normalize(adminEmail),
              "Administrator",
              encoder.encode(adminPassword),
              "admin"));
    }
  }

  static String normalize(String email) {
    return email.trim().toLowerCase(Locale.ROOT);
  }

  static void validatePassword(String password) {
    if (password.getBytes(StandardCharsets.UTF_8).length > 72)
      throw new ApiError(400, "Password must contain at most 72 UTF-8 bytes.");
  }

  @Transactional
  public Map<String, Object> signup(Signup request) {
    validatePassword(request.password());
    String email = normalize(request.email());
    if (users.findByEmail(email).isPresent())
      throw new ApiError(409, "This email address is already registered.");
    User user =
        users.saveAndFlush(
            new User(
                UUID.randomUUID().toString(),
                email,
                request.name().trim(),
                encoder.encode(request.password()),
                "fan"));
    return issue(user);
  }

  public Map<String, Object> login(Login request) {
    validatePassword(request.password());
    User user = users.findByEmail(normalize(request.email())).orElse(null);
    String hash =
        user == null
            ? "$2a$12$ClFyd6P0EXs8i3l6xxJJ5eQyMRoEPmP6W.fSGiQe0JaEnK4c9xTjW"
            : user.passwordHash;
    boolean valid = encoder.matches(request.password(), hash);
    if (user == null || !valid) throw new ApiError(401, "Invalid email or password.");
    return issue(user);
  }

  Map<String, Object> issue(User user) {
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    db.update(
        "INSERT INTO auth_tokens VALUES(?,?,?)",
        digest(token),
        user.id,
        Timestamp.from(Instant.now().plusSeconds(hours * 3600L)));
    return Map.of("token", token, "user", user.view());
  }

  public User resolve(String token) {
    if (token == null || token.length() > 100) return null;
    List<String> ids =
        db.query(
            "SELECT user_id FROM auth_tokens WHERE token_hash=? AND expires_at>?",
            (r, n) -> r.getString(1),
            digest(token),
            Timestamp.from(Instant.now()));
    return ids.isEmpty() ? null : users.findById(ids.getFirst()).orElse(null);
  }

  public void logout(String token) {
    if (token != null) db.update("DELETE FROM auth_tokens WHERE token_hash=?", digest(token));
  }

  static String digest(String token) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  public record Signup(
      @NotBlank @Email @Size(max = 254) String email,
      @NotBlank @Size(min = 12, max = 72) String password,
      @NotBlank @Size(max = 60) String name) {}

  public record Login(
      @NotBlank @Email @Size(max = 254) String email, @NotBlank @Size(max = 72) String password) {}

  @RestController
  @RequestMapping("/api/auth")
  static class Controller {
    final Auth auth;
    final RateLimiter rates;

    Controller(Auth auth, RateLimiter rates) {
      this.auth = auth;
      this.rates = rates;
    }

    @PostMapping("/signup")
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    Map<String, Object> signup(@Valid @RequestBody Signup body, HttpServletRequest request) {
      rates.check("auth:" + request.getRemoteAddr(), 10, 60);
      return auth.signup(body);
    }

    @PostMapping("/login")
    Map<String, Object> login(@Valid @RequestBody Login body, HttpServletRequest request) {
      rates.check("auth:" + request.getRemoteAddr(), 10, 60);
      return auth.login(body);
    }

    @PostMapping("/logout")
    Map<String, Boolean> logout(
        @RequestHeader(value = "Authorization", required = false) String header) {
      auth.logout(header == null ? null : header.substring(7));
      return Map.of("ok", true);
    }

    @GetMapping("/me")
    Map<String, Object> me(org.springframework.security.core.Authentication authentication) {
      return ((User) authentication.getPrincipal()).view();
    }
  }
}

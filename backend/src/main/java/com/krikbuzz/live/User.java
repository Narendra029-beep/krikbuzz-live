package com.krikbuzz.live;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "users")
public class User {
  @Id String id;

  @Column(nullable = false, unique = true, length = 254)
  String email;

  @Column(nullable = false, length = 60)
  String name;

  @Column(name = "password_hash", nullable = false, length = 100)
  String passwordHash;

  @Column(nullable = false, length = 10)
  String role;

  @Column(name = "created_at", nullable = false)
  Instant createdAt;

  protected User() {}

  User(String id, String email, String name, String hash, String role) {
    this.id = id;
    this.email = email;
    this.name = name;
    passwordHash = hash;
    this.role = role;
    createdAt = Instant.now();
  }

  public java.util.Map<String, Object> view() {
    return java.util.Map.of("id", id, "email", email, "name", name, "role", role);
  }
}

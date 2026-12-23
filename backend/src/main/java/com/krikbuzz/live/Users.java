package com.krikbuzz.live;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface Users extends JpaRepository<User, String> {
  Optional<User> findByEmail(String email);
}

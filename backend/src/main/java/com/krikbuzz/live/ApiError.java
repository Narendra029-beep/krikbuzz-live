package com.krikbuzz.live;

import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

public class ApiError extends RuntimeException {
  final int status;

  public ApiError(int status, String message) {
    super(message);
    this.status = status;
  }

  @RestControllerAdvice
  static class Handler {
    @ExceptionHandler(ApiError.class)
    org.springframework.http.ResponseEntity<?> known(ApiError e) {
      return org.springframework.http.ResponseEntity.status(e.status)
          .body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler({
      MethodArgumentNotValidException.class,
      HttpMessageNotReadableException.class,
      IllegalArgumentException.class
    })
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> invalid(Exception e) {
      return Map.of("error", "Invalid request. Check the supplied fields.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> conflict() {
      return Map.of("error", "This operation conflicts with an existing record.");
    }

    @ExceptionHandler(DataAccessException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    Map<String, String> unavailable() {
      return Map.of("error", "Storage is temporarily unavailable. Please retry.");
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    Map<String, String> unexpected(Exception e) {
      org.slf4j.LoggerFactory.getLogger(Handler.class)
          .error("Unexpected request failure: {}", e.getClass().getSimpleName());
      return Map.of("error", "An unexpected error occurred.");
    }
  }
}

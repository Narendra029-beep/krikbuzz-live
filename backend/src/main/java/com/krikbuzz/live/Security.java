package com.krikbuzz.live;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.*;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration
public class Security {
  @Bean
  SecurityFilterChain chain(
      HttpSecurity http, Auth auth, @Value("${app.allowed-origins}") String origins)
      throws Exception {
    CorsConfiguration cors = new CorsConfiguration();
    cors.setAllowedOrigins(Arrays.asList(origins.split(",")));
    cors.setAllowedMethods(List.of("GET", "POST", "DELETE", "OPTIONS"));
    cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    cors.setAllowCredentials(false);
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", cors);
    return http.csrf(c -> c.disable())
        .cors(c -> c.configurationSource(source))
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .headers(h ->
            h.contentSecurityPolicy(
                c -> c.policyDirectives("default-src 'none'; frame-ancestors 'none'")))
        .authorizeHttpRequests(a ->
            a.requestMatchers(HttpMethod.OPTIONS, "/**")
                .permitAll()
                .requestMatchers(
                    "/api/health", "/api/push/key", "/ws", "/api/auth/signup", "/api/auth/login")
                .permitAll()
                .requestMatchers(HttpMethod.GET, "/api/matches/**")
                .permitAll()
                .requestMatchers(HttpMethod.POST, "/api/matches/*/ask")
                .permitAll()
                .requestMatchers("/api/matches/*/simulate")
                .hasRole("admin")
                .anyRequest()
                .authenticated())
        .exceptionHandling(e ->
            e.authenticationEntryPoint((q, r, x) -> error(r, 401, "Authentication required."))
                .accessDeniedHandler((q, r, x) -> error(r, 403, "Administrator access required.")))
        .addFilterBefore(
            new OncePerRequestFilter() {
              protected void doFilterInternal(
                  HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                  throws ServletException, IOException {
                if (request.getContentLengthLong() > 16384) {
                  error(response, 413, "Request too large.");
                  return;
                }
                String header = request.getHeader("Authorization");
                if (header != null) {
                  if (!header.startsWith("Bearer ")) {
                    error(response, 401, "Invalid authorization header.");
                    return;
                  }
                  User user;
                  try {
                    user = auth.resolve(header.substring(7));
                  } catch (org.springframework.dao.DataAccessException unavailable) {
                    error(response, 503, "Authentication storage is temporarily unavailable.");
                    return;
                  }
                  if (user == null) {
                    error(response, 401, "Token is invalid or expired.");
                    return;
                  }
                  SecurityContextHolder.getContext()
                      .setAuthentication(
                          new UsernamePasswordAuthenticationToken(
                              user,
                              null,
                              List.of(new SimpleGrantedAuthority("ROLE_" + user.role))));
                }
                if (java.util.List.of("POST", "PUT", "PATCH", "DELETE")
                    .contains(request.getMethod())) {
                  try {
                    chain.doFilter(new BoundedRequest(request), response);
                  } catch (BoundedRequest.TooLarge tooLarge) {
                    error(response, 413, "Request too large.");
                  }
                } else chain.doFilter(request, response);
              }
            },
            UsernamePasswordAuthenticationFilter.class)
        .build();
  }

  static void error(HttpServletResponse response, int status, String text) throws IOException {
    response.setStatus(status);
    response.setContentType("application/json");
    response.getWriter().write("{\"error\":\"" + text + "\"}");
  }
}

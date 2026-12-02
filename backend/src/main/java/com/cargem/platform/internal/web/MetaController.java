package com.cargem.platform.internal.web;

import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Health and build information. Public by design and served on the management port, which Caddy
 * does not expose; the Docker healthcheck and the deploy gate use it.
 */
@RestController
@RequestMapping("/api/v1/meta")
public class MetaController {

  private final JdbcTemplate jdbc;
  private final String version;

  public MetaController(JdbcTemplate jdbc, @Value("${cargem.app.version:0.1.0}") String version) {
    this.jdbc = jdbc;
    this.version = version;
  }

  @GetMapping("/health")
  public ResponseEntity<Map<String, Object>> health() {
    Integer probe = jdbc.queryForObject("select 1", Integer.class);
    boolean dbUp = probe != null && probe == 1;
    return ResponseEntity.status(dbUp ? 200 : 503)
        .body(
            Map.of(
                "status",
                dbUp ? "UP" : "DOWN",
                "version",
                version,
                "timestamp",
                Instant.now().toString()));
  }

  @GetMapping("/info")
  public Map<String, String> info() {
    return Map.of(
        "name", "Cargem Inventory",
        "version", version,
        "apiVersion", "v1");
  }
}

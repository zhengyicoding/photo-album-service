package com.example.album.chaos.quiesce;

import com.example.album.chaos.infra.Compose;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads in-flight state from the chaos stack: each replica's actuator metrics {@code
 * tomcat.threads.busy} and {@code hikaricp.connections.active} (read inside the container), and the
 * number of PENDING/EXPIRING photo rows. Single attempt per read; failures become {@code error}.
 */
public final class ApiProbe implements Quiescer.Probe {

  private static final ObjectMapper JSON = new ObjectMapper();

  private final Compose compose;
  private final List<String> replicas;
  private final String jdbcUrl;
  private final String user;
  private final String password;

  public ApiProbe(
      Compose compose, List<String> replicas, String jdbcUrl, String user, String password) {
    this.compose = compose;
    this.replicas = List.copyOf(replicas);
    this.jdbcUrl = jdbcUrl;
    this.user = user;
    this.password = password;
  }

  @Override
  public Quiescer.Reading read() {
    Map<String, Integer> busy = new LinkedHashMap<>();
    Map<String, Integer> active = new LinkedHashMap<>();
    List<String> errors = new ArrayList<>();
    for (String r : replicas) {
      Integer b = metric(r, "tomcat.threads.busy");
      Integer a = metric(r, "hikaricp.connections.active");
      if (b == null || a == null) {
        errors.add(r + ": metrics unavailable");
      } else {
        busy.put(r, b);
        active.put(r, a);
      }
    }
    long rows = -1;
    try (Connection c = DriverManager.getConnection(jdbcUrl, user, password);
        Statement s = c.createStatement();
        ResultSet rs =
            s.executeQuery("SELECT count(*) FROM photo WHERE status IN ('PENDING', 'EXPIRING')")) {
      rs.next();
      rows = rs.getLong(1);
    } catch (SQLException e) {
      errors.add("db: " + e.getMessage());
    }
    return new Quiescer.Reading(
        busy, active, rows, errors.isEmpty() ? null : String.join("; ", errors));
  }

  private Integer metric(String replica, String name) {
    Compose.Result r =
        compose.run(
            Duration.ofSeconds(10),
            "exec",
            "-T",
            replica,
            "curl",
            "-s",
            "-m",
            "2",
            "http://localhost:8080/actuator/metrics/" + name);
    try {
      JsonNode node = JSON.readTree(r.output());
      for (JsonNode m : node.path("measurements")) {
        if ("VALUE".equals(m.path("statistic").asText())) {
          return (int) Math.round(m.path("value").asDouble());
        }
      }
    } catch (Exception e) {
      return null;
    }
    return null;
  }
}

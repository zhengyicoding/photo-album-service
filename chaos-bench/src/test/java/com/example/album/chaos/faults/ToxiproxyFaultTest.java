package com.example.album.chaos.faults;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import eu.rekawek.toxiproxy.ToxiproxyClient;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.Network;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.toxiproxy.ToxiproxyContainer;
import org.testcontainers.utility.DockerImageName;

/** The Toxiproxy faults used by F2/F3, against a real Toxiproxy in front of Postgres. */
class ToxiproxyFaultTest {

  static final Network NET = Network.newNetwork();
  static final PostgreSQLContainer PG =
      new PostgreSQLContainer(DockerImageName.parse("postgres:16.16"))
          .withNetwork(NET)
          .withNetworkAliases("postgres");
  static final ToxiproxyContainer TOXI =
      new ToxiproxyContainer(DockerImageName.parse("ghcr.io/shopify/toxiproxy:2.13.0"))
          .withNetwork(NET);
  static ToxiproxyClient client;

  @BeforeAll
  static void start() throws Exception {
    PG.start();
    TOXI.start();
    client = new ToxiproxyClient(TOXI.getHost(), TOXI.getControlPort());
    client.createProxy("postgres", "0.0.0.0:8666", "postgres:5432");
  }

  @AfterAll
  static void stop() {
    TOXI.stop();
    PG.stop();
    NET.close();
  }

  Connection connect() throws SQLException {
    String url =
        "jdbc:postgresql://"
            + TOXI.getHost()
            + ":"
            + TOXI.getMappedPort(8666)
            + "/"
            + PG.getDatabaseName()
            + "?connectTimeout=2";
    return DriverManager.getConnection(url, PG.getUsername(), PG.getPassword());
  }

  @Test
  void disableRefusesConnectionsUntilStopped() throws Exception {
    ToxiproxyFault f = ToxiproxyFault.disable(client, "postgres");
    f.start();
    try {
      assertThatThrownBy(this::connect).isInstanceOf(SQLException.class);
    } finally {
      f.stop();
    }
    try (Connection c = connect()) {
      assertThat(c.isValid(2)).isTrue();
    }
  }

  @Test
  void latencyAddsAtLeastTheConfiguredDelayPerRoundTrip() throws Exception {
    try (Connection c = connect()) {
      ToxiproxyFault f = ToxiproxyFault.latency(client, "postgres", 200);
      f.start();
      try {
        long start = System.nanoTime();
        c.createStatement().execute("SELECT 1");
        assertThat((System.nanoTime() - start) / 1_000_000).isGreaterThanOrEqualTo(200);
      } finally {
        f.stop();
      }
      long start = System.nanoTime();
      c.createStatement().execute("SELECT 1");
      assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(200);
    }
  }
}

package com.example.album.chaos.faults;

import com.example.album.chaos.health.HealthProbe;
import com.example.album.chaos.infra.Compose;
import java.time.Duration;

/**
 * F1: SIGKILL one api replica; {@link #stop()} starts it again and returns once it is ready, which
 * is t_fault_stop (scenarios.F1.fault.t_fault_stop).
 */
public final class ComposeKillFault implements Fault {

  private final Compose compose;
  private final HealthProbe health;
  private final String service;

  public ComposeKillFault(Compose compose, HealthProbe health, String service) {
    this.compose = compose;
    this.health = health;
    this.service = service;
  }

  @Override
  public String describe() {
    return "SIGKILL " + service + ", restart, wait for readiness";
  }

  @Override
  public void start() {
    Compose.Result r = compose.run(Duration.ofSeconds(30), "kill", "-s", "SIGKILL", service);
    if (r.exitCode() != 0) {
      throw new IllegalStateException("kill failed: " + r.output());
    }
  }

  @Override
  public void stop() {
    Compose.Result r = compose.run(Duration.ofSeconds(60), "start", service);
    if (r.exitCode() != 0) {
      throw new IllegalStateException("start failed: " + r.output());
    }
    if (!health.awaitReplicaReady(service, Duration.ofSeconds(90))) {
      throw new IllegalStateException(service + " did not become ready after restart");
    }
  }
}

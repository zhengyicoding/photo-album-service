package com.example.album.chaos.faults;

import eu.rekawek.toxiproxy.Proxy;
import eu.rekawek.toxiproxy.ToxiproxyClient;
import eu.rekawek.toxiproxy.model.ToxicDirection;
import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Toxiproxy faults on a named proxy of the chaos stack: disable it (connections closed, new ones
 * refused) or add downstream latency.
 */
public final class ToxiproxyFault implements Fault {

  private static final String TOXIC = "chaos-latency";

  private final ToxiproxyClient client;
  private final String proxy;
  private final boolean disable;
  private final long latencyMs;

  private ToxiproxyFault(ToxiproxyClient client, String proxy, boolean disable, long latencyMs) {
    this.client = client;
    this.proxy = proxy;
    this.disable = disable;
    this.latencyMs = latencyMs;
  }

  public static ToxiproxyFault disable(ToxiproxyClient client, String proxy) {
    return new ToxiproxyFault(client, proxy, true, 0);
  }

  public static ToxiproxyFault latency(ToxiproxyClient client, String proxy, long latencyMs) {
    return new ToxiproxyFault(client, proxy, false, latencyMs);
  }

  @Override
  public String describe() {
    return disable
        ? "Toxiproxy " + proxy + " disabled"
        : "Toxiproxy " + proxy + " downstream latency " + latencyMs + " ms";
  }

  @Override
  public void start() {
    try {
      Proxy p = client.getProxy(proxy);
      if (disable) {
        p.disable();
      } else {
        p.toxics().latency(TOXIC, ToxicDirection.DOWNSTREAM, latencyMs).setJitter(0);
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  @Override
  public void stop() {
    try {
      Proxy p = client.getProxy(proxy);
      if (disable) {
        p.enable();
      } else {
        p.toxics().get(TOXIC).remove();
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** Leaves every proxy enabled and toxic-free (run before each scenario). */
  public static void reset(ToxiproxyClient client) {
    try {
      client.reset();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}

package com.example.album.chaos.log;

/**
 * One F9 slow-client connection.
 *
 * @param endReason {@code response} (the server answered before the body was complete), {@code
 *     server_closed}, {@code ran_to_completion} (the whole body was accepted and answered), or
 *     {@code client_stopped} (still open at t_fault_stop, closed by the harness)
 */
public record SlowClientRecord(String kind, long firstByteMs, long endMs, String endReason) {

  public static final String RESPONSE = "response";
  public static final String SERVER_CLOSED = "server_closed";
  public static final String RAN_TO_COMPLETION = "ran_to_completion";
  public static final String CLIENT_STOPPED = "client_stopped";

  public SlowClientRecord(long firstByteMs, long endMs, String endReason) {
    this("slow_client", firstByteMs, endMs, endReason);
  }

  /** True if the server, not the client, ended the connection before the body was complete. */
  public boolean endedByServer() {
    return endReason.equals(RESPONSE) || endReason.equals(SERVER_CLOSED);
  }
}

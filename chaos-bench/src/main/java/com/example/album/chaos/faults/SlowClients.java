package com.example.album.chaos.faults;

import com.example.album.chaos.load.Images;
import com.example.album.chaos.log.NdjsonLog;
import com.example.album.chaos.log.SlowClientRecord;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * F9: {@code clients} concurrent raw-socket connections, each sending a valid multipart upload of
 * {@code bodyBytes} at {@code bytesPerSecond}; a new one starts whenever one ends, until {@link
 * #stop()}. Each connection's outcome is written as a {@link SlowClientRecord}. Gatling can't
 * throttle a request body, hence this small client.
 */
public final class SlowClients implements Fault {

  private final String host;
  private final int port;
  private final String path;
  private final int clients;
  private final int bodyBytes;
  private final int bytesPerSecond;
  private final NdjsonLog log;
  private final AtomicBoolean running = new AtomicBoolean();
  private final List<Thread> threads = new ArrayList<>();
  private final List<Socket> open = java.util.Collections.synchronizedList(new ArrayList<>());

  public SlowClients(
      String host,
      int port,
      String path,
      int clients,
      int bodyBytes,
      int bytesPerSecond,
      NdjsonLog log) {
    this.host = host;
    this.port = port;
    this.path = path;
    this.clients = clients;
    this.bodyBytes = bodyBytes;
    this.bytesPerSecond = bytesPerSecond;
    this.log = log;
  }

  @Override
  public String describe() {
    return clients + " slow uploads of " + bodyBytes + " B at " + bytesPerSecond + " B/s";
  }

  @Override
  public void start() {
    running.set(true);
    for (int i = 0; i < clients; i++) {
      threads.add(
          Thread.ofVirtual()
              .name("slow-client-" + i)
              .start(
                  () -> {
                    while (running.get()) {
                      log.write(oneUpload());
                    }
                  }));
    }
  }

  @Override
  public void stop() {
    running.set(false);
    synchronized (open) {
      for (Socket s : open) {
        try {
          s.close();
        } catch (IOException ignored) {
          // already closed
        }
      }
    }
    for (Thread t : threads) {
      try {
        t.join(5_000);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }
  }

  /** For tests: run {@link #oneUpload()} without starting the client threads. */
  SlowClientRecord uploadOnce() {
    running.set(true);
    try {
      return oneUpload();
    } finally {
      running.set(false);
    }
  }

  /** One trickled upload; returns how it ended. */
  SlowClientRecord oneUpload() {
    String boundary = "slow" + System.nanoTime();
    byte[] image = Images.png(bodyBytes);
    byte[] head =
        ("--"
                + boundary
                + "\r\nContent-Disposition: form-data; name=\"image\"; filename=\"slow.png\""
                + "\r\nContent-Type: image/png\r\n\r\n")
            .getBytes(StandardCharsets.US_ASCII);
    byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.US_ASCII);
    byte[] body = new byte[head.length + image.length + tail.length];
    System.arraycopy(head, 0, body, 0, head.length);
    System.arraycopy(image, 0, body, head.length, image.length);
    System.arraycopy(tail, 0, body, head.length + image.length, tail.length);
    String headers =
        "POST "
            + path
            + " HTTP/1.1\r\nHost: "
            + host
            + ":"
            + port
            + "\r\nContent-Type: multipart/form-data; boundary="
            + boundary
            + "\r\nContent-Length: "
            + body.length
            + "\r\nConnection: close\r\n\r\n";

    long first = System.currentTimeMillis();
    try (Socket socket = new Socket()) {
      open.add(socket);
      socket.connect(new InetSocketAddress(host, port), 5_000);
      OutputStream out = socket.getOutputStream();
      InputStream in = socket.getInputStream();
      AtomicBoolean answered = new AtomicBoolean();
      AtomicBoolean closedByServer = new AtomicBoolean();
      Thread reader =
          Thread.ofVirtual()
              .start(
                  () -> {
                    try {
                      int b = in.read();
                      if (b >= 0) {
                        answered.set(true);
                      } else {
                        closedByServer.set(true);
                      }
                    } catch (IOException e) {
                      closedByServer.set(true);
                    }
                  });
      first = System.currentTimeMillis();
      out.write(headers.getBytes(StandardCharsets.US_ASCII));
      out.flush();
      int sent = 0;
      while (sent < body.length) {
        if (!running.get()) {
          return new SlowClientRecord(
              first, System.currentTimeMillis(), SlowClientRecord.CLIENT_STOPPED);
        }
        if (answered.get() || closedByServer.get()) {
          break;
        }
        int n = Math.min(bytesPerSecond, body.length - sent);
        try {
          out.write(body, sent, n);
          out.flush();
        } catch (IOException e) {
          closedByServer.set(true);
          break;
        }
        sent += n;
        if (sent < body.length) {
          // Wait for the next second's chunk, but notice a server close or answer within 50 ms.
          long next = System.currentTimeMillis() + 1_000;
          while (System.currentTimeMillis() < next
              && !answered.get()
              && !closedByServer.get()
              && running.get()) {
            Thread.sleep(50);
          }
        }
      }
      if (sent >= body.length) {
        // The server accepted the whole trickled body: it did not reclaim the connection.
        reader.join(30_000);
        return new SlowClientRecord(
            first, System.currentTimeMillis(), SlowClientRecord.RAN_TO_COMPLETION);
      }
      return new SlowClientRecord(
          first,
          System.currentTimeMillis(),
          answered.get() ? SlowClientRecord.RESPONSE : SlowClientRecord.SERVER_CLOSED);
    } catch (IOException e) {
      return new SlowClientRecord(
          first,
          System.currentTimeMillis(),
          running.get() ? SlowClientRecord.SERVER_CLOSED : SlowClientRecord.CLIENT_STOPPED);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return new SlowClientRecord(
          first, System.currentTimeMillis(), SlowClientRecord.CLIENT_STOPPED);
    }
  }
}

package com.example.album.chaos.faults;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.album.chaos.log.NdjsonLog;
import com.example.album.chaos.log.SlowClientRecord;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** F9 slow-client outcomes against stub servers (3 KiB body at 1 KiB/s: about 3 s). */
class SlowClientsTest {

  @TempDir Path dir;

  SlowClients client(int port) {
    return new SlowClients(
        "127.0.0.1",
        port,
        "/albums/1/photos",
        1,
        3 * 1024,
        1024,
        new NdjsonLog(dir.resolve("s.ndjson")));
  }

  @Test
  void serverThatClosesMidBodyIsRecordedAsReclaimed() throws Exception {
    try (ServerSocket ss = new ServerSocket(0)) {
      Thread server =
          Thread.ofVirtual()
              .start(
                  () -> {
                    try (Socket s = ss.accept()) {
                      s.setSoTimeout(1_500);
                      InputStream in = s.getInputStream();
                      long end = System.currentTimeMillis() + 1_500;
                      while (System.currentTimeMillis() < end && in.read() >= 0) {
                        // read for 1.5 s, then hang up (a server-side timeout)
                      }
                    } catch (Exception ignored) {
                      // closing is the point
                    }
                  });
      SlowClientRecord r = client(ss.getLocalPort()).uploadOnce();
      server.join(5_000);
      assertThat(r.endReason()).isEqualTo(SlowClientRecord.SERVER_CLOSED);
      assertThat(r.endedByServer()).isTrue();
      assertThat(r.endMs() - r.firstByteMs()).isLessThan(3_000);
    }
  }

  @Test
  void serverThatAcceptsTheWholeTrickleIsRecordedAsRanToCompletion() throws Exception {
    try (ServerSocket ss = new ServerSocket(0)) {
      Thread server =
          Thread.ofVirtual()
              .start(
                  () -> {
                    try (Socket s = ss.accept()) {
                      InputStream in = s.getInputStream();
                      StringBuilder head = new StringBuilder();
                      while (!head.toString().endsWith("\r\n\r\n")) {
                        head.append((char) in.read());
                      }
                      int length =
                          Integer.parseInt(
                              head.toString().replaceAll("(?s).*Content-Length: (\\d+).*", "$1"));
                      in.readNBytes(length);
                      OutputStream out = s.getOutputStream();
                      out.write(
                          "HTTP/1.1 201 Created\r\nContent-Length: 0\r\n\r\n"
                              .getBytes(StandardCharsets.US_ASCII));
                      out.flush();
                    } catch (Exception ignored) {
                      // test server
                    }
                  });
      SlowClientRecord r = client(ss.getLocalPort()).uploadOnce();
      server.join(10_000);
      assertThat(r.endReason()).isEqualTo(SlowClientRecord.RAN_TO_COMPLETION);
      assertThat(r.endedByServer()).isFalse();
      assertThat(r.endMs() - r.firstByteMs()).isGreaterThanOrEqualTo(2_000);
    }
  }
}

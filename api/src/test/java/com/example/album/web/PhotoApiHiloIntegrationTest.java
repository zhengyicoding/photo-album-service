package com.example.album.web;

import static com.example.album.TestHttp.assertProblem;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.album.TestInfrastructure;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/**
 * Every {@link PhotoApiIntegrationTest} case again under {@code ids.mode=hilo}, plus what differs:
 * ids come from per-replica blocks, and the INSERT's foreign key is the album check.
 */
@TestPropertySource(properties = "album.ids.mode=hilo")
class PhotoApiHiloIntegrationTest extends PhotoApiIntegrationTest {

  long stagingObjects() {
    return s3.listObjectsV2(b -> b.bucket(TestInfrastructure.BUCKET).prefix("staging/"))
        .contents()
        .size();
  }

  @Test
  void idsComeFromOneBlockPerSequence() {
    long a =
        http.postJson("/albums", "{\"title\":\"T\",\"artist\":\"A\",\"year\":2000}")
            .jsonLong("$.albumId");
    // setUp created albumId from the same block; hilo hands out consecutive ids within a block.
    assertThat(a).isEqualTo(albumId + 1);
    long p1 = upload(albumId, png(100, 10), "image/png").jsonLong("$.photoId");
    long p2 = upload(albumId, png(100, 11), "image/png").jsonLong("$.photoId");
    assertThat(p2).isEqualTo(p1 + 1);
  }

  @Test
  void unknownAlbumIs404AfterStagingAndLeavesNoStagingObject() {
    long before = stagingObjects();
    assertProblem(upload(987654321, png(100, 12), "image/png"), 404, "ALBUM_NOT_FOUND");
    assertThat(photoRows()).isZero();
    assertThat(stagingObjects()).isEqualTo(before);
  }
}

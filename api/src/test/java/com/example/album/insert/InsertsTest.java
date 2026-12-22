package com.example.album.insert;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.album.common.persistence.AlbumRepository;
import com.example.album.common.persistence.PhotoRepository;
import com.example.album.ids.Ids;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class InsertsTest {

  @Test
  void batchingUnderIdentityIdsRefusesToStart() {
    Ids ids = mock(Ids.class);
    when(ids.hilo()).thenReturn(false);
    InsertProperties on =
        new InsertProperties(
            InsertProperties.Batching.ON,
            50,
            Duration.ofMillis(5),
            1000,
            2,
            Duration.ofSeconds(32));
    assertThatThrownBy(
            () ->
                new Inserts(
                    on,
                    ids,
                    mock(AlbumRepository.class),
                    mock(PhotoRepository.class),
                    mock(JdbcTemplate.class),
                    new SimpleMeterRegistry()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("requires album.ids.mode=hilo");
  }
}

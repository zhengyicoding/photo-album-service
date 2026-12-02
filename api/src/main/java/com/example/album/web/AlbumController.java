package com.example.album.web;

import com.example.album.common.domain.Album;
import com.example.album.common.domain.AlbumNotFoundException;
import com.example.album.common.persistence.AlbumRepository;
import com.example.album.ids.Ids;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Album CRUD (SPEC §4.1). Errors are rendered as RFC 7807 problems by {@link ProblemAdvice}. */
@RestController
@RequestMapping("/albums")
public class AlbumController {

  static final int MAX_PAGE_SIZE = 100;

  private final AlbumRepository albums;
  private final Ids ids;

  public AlbumController(AlbumRepository albums, Ids ids) {
    this.albums = albums;
    this.ids = ids;
  }

  @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<CreatedAlbumResponse> create(@Valid @RequestBody AlbumRequest request) {
    Album album =
        ids.hilo()
            ? albums.insert(ids.nextAlbumId(), request.toFields())
            : albums.insert(request.toFields());
    return ResponseEntity.created(URI.create("/albums/" + album.id()))
        .body(new CreatedAlbumResponse(album.id()));
  }

  @GetMapping("/{id}")
  public AlbumResponse get(@PathVariable long id) {
    return albums
        .findById(id)
        .map(AlbumResponse::from)
        .orElseThrow(() -> new AlbumNotFoundException(id));
  }

  @GetMapping
  public PageResponse<AlbumResponse> list(
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) int size) {
    List<Album> rows = albums.findPage((long) page * size, size + 1);
    boolean hasNext = rows.size() > size;
    List<AlbumResponse> items = rows.stream().limit(size).map(AlbumResponse::from).toList();
    return new PageResponse<>(items, page, size, hasNext);
  }

  @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
  public AlbumResponse update(@PathVariable long id, @Valid @RequestBody AlbumRequest request) {
    return albums
        .update(id, request.toFields())
        .map(AlbumResponse::from)
        .orElseThrow(() -> new AlbumNotFoundException(id));
  }

  @DeleteMapping("/{id}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable long id) {
    if (!albums.delete(id)) {
      throw new AlbumNotFoundException(id);
    }
  }
}

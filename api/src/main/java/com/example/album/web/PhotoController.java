package com.example.album.web;

import com.example.album.photo.PhotoService;
import com.example.album.photo.PhotoService.PhotoView;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Photo upload and metadata (SPEC §4.1). M3 handles every upload synchronously. */
@RestController
@RequestMapping("/albums/{albumId}/photos")
public class PhotoController {

  private final PhotoService photos;

  public PhotoController(PhotoService photos) {
    this.photos = photos;
  }

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<UploadedPhotoResponse> upload(
      @PathVariable long albumId, @RequestPart("image") MultipartFile image) {
    PhotoView view = photos.upload(albumId, image);
    long photoId = view.photo().id();
    URI url = view.url();
    if (url == null) {
      throw new IllegalStateException("Completed upload has no URL");
    }
    return ResponseEntity.created(URI.create("/albums/" + albumId + "/photos/" + photoId))
        .body(new UploadedPhotoResponse(photoId, url));
  }

  @GetMapping("/{photoId}")
  public PhotoResponse get(@PathVariable long albumId, @PathVariable long photoId) {
    return PhotoResponse.from(photos.get(albumId, photoId));
  }
}

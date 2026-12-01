package com.example.album;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Entry point for the album REST API. */
@SpringBootApplication
public class AlbumApiApplication {

  public static void main(String[] args) {
    SpringApplication.run(AlbumApiApplication.class, args);
  }
}

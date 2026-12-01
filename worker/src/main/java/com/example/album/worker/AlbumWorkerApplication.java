package com.example.album.worker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Entry point for the SQS consumer that processes large photo uploads (implemented in M5). */
@SpringBootApplication
public class AlbumWorkerApplication {

  public static void main(String[] args) {
    SpringApplication.run(AlbumWorkerApplication.class, args);
  }
}

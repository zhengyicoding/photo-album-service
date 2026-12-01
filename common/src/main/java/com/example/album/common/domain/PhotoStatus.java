package com.example.album.common.domain;

/** Lifecycle of a photo. Sync uploads are written as COMPLETED; async ones start PENDING (M5). */
public enum PhotoStatus {
  PENDING,
  COMPLETED,
  FAILED
}

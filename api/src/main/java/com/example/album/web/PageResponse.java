package com.example.album.web;

import java.util.List;

/**
 * One page of results. There is deliberately no total count: {@code COUNT(*)} on every list call
 * would be the most expensive query in the read path. {@code hasNext} comes from fetching one extra
 * row.
 */
public record PageResponse<T>(List<T> items, int page, int size, boolean hasNext) {}

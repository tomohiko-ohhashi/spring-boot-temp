package com.example.app.common;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Paging parameters ({@code ?page=0&size=20}), bound from the query string.
 *
 * @param page zero-based page index
 * @param size items per page (1–100)
 */
public record PageQuery(@Min(0) Integer page, @Min(1) @Max(100) Integer size) {

  public PageQuery {
    page = page == null ? 0 : page;
    size = size == null ? 20 : size;
  }

  public long offset() {
    return (long) page * size;
  }
}

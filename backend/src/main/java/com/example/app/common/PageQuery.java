package com.example.app.common;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;

/**
 * Paging parameters ({@code ?page=0&size=20}), bound from the query string. Both may be left out;
 * use {@link #pageIndex()} and {@link #pageSize()}, which fill in the defaults.
 *
 * @param page zero-based page index
 * @param size items per page (1–100)
 */
public record PageQuery(@Min(0) @Nullable Integer page, @Min(1) @Max(100) @Nullable Integer size) {

  public static final int DEFAULT_SIZE = 20;

  public int pageIndex() {
    return page == null ? 0 : page;
  }

  public int pageSize() {
    return size == null ? DEFAULT_SIZE : size;
  }

  public long offset() {
    return (long) pageIndex() * pageSize();
  }
}

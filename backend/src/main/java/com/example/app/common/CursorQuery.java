package com.example.app.common;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Cursor paging parameters ({@code ?cursor=...&size=20}). Leave {@code cursor} out for the first
 * page, then pass the {@code nextCursor} of the previous response.
 *
 * @param cursor where the previous page ended (opaque)
 * @param size items per page (1–100)
 */
public record CursorQuery(
    @Size(max = 200) @Nullable String cursor, @Min(1) @Max(100) @Nullable Integer size) {

  public int pageSize() {
    return size == null ? PageQuery.DEFAULT_SIZE : size;
  }
}

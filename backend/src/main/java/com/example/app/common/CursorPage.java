package com.example.app.common;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * One page of a list read with a cursor ("keyset pagination"): the database continues right after
 * the last row it returned, through the index, instead of counting and skipping rows. Pages stay
 * fast however deep you go and nothing is shown twice when rows are added meanwhile, which suits
 * infinite scrolling. Use {@link PageResponse} instead when users jump to page N.
 *
 * @param items the rows of this page
 * @param nextCursor pass as {@code ?cursor=} for the next page; null on the last page
 */
public record CursorPage<T>(
    List<T> items, @Schema(types = {"string", "null"}) @Nullable String nextCursor) {

  /**
   * Builds a page from rows fetched with {@code LIMIT size + 1}: the extra row only tells that
   * there is more.
   *
   * @param position the sort key of a row, which the next page continues after
   */
  public static <T> CursorPage<T> of(
      List<T> rows, int size, Function<T, Cursor.Position> position) {
    if (rows.size() <= size) {
      return new CursorPage<>(rows, null);
    }
    List<T> items = rows.subList(0, size);
    return new CursorPage<>(items, Cursor.encode(position.apply(items.getLast())));
  }

  public <R> CursorPage<R> map(Function<T, R> mapper) {
    return new CursorPage<>(items.stream().map(mapper).toList(), nextCursor);
  }

  /** Helper for the common sort key (timestamp, id). */
  public static Cursor.Position at(Instant timestamp, UUID id) {
    return new Cursor.Position(timestamp, id);
  }
}

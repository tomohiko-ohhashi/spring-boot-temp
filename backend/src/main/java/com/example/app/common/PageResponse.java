package com.example.app.common;

import java.util.List;
import java.util.function.Function;

/** One page of results. {@code page} is zero-based. */
public record PageResponse<T>(
    List<T> content, int page, int size, long totalElements, int totalPages) {

  public static <T> PageResponse<T> of(List<T> content, PageQuery query, long totalElements) {
    int totalPages = (int) ((totalElements + query.pageSize() - 1) / query.pageSize());
    return new PageResponse<>(
        content, query.pageIndex(), query.pageSize(), totalElements, totalPages);
  }

  public <R> PageResponse<R> map(Function<T, R> mapper) {
    return new PageResponse<>(
        content.stream().map(mapper).toList(), page, size, totalElements, totalPages);
  }
}

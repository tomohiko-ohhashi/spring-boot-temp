package com.example.app.common;

import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;

/**
 * Search text for SQL {@code LIKE}/{@code ILIKE}. PostgreSQL's default escape character is {@code
 * \}.
 */
public final class LikePatterns {

  private LikePatterns() {}

  /**
   * The trimmed text with LIKE's own wildcards taken literally, to put between {@code %}s; null
   * when there is nothing to search for.
   */
  public static @Nullable String contains(@Nullable String text) {
    if (!StringUtils.hasText(text)) {
      return null;
    }
    return text.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  /**
   * The trimmed text as typed, for pg_trgm's similarity operators ({@code <%}, {@code
   * word_similarity}), which have no wildcards; null when there is nothing to search for.
   */
  public static @Nullable String words(@Nullable String text) {
    return StringUtils.hasText(text) ? text.trim() : null;
  }
}

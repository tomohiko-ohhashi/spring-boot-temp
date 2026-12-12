package com.example.app.note;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.jspecify.annotations.Nullable;

/**
 * SQL lives in resources/mapper/NoteMapper.xml. Every statement is scoped by {@code ownerId}, so a
 * user can never read or change someone else's note.
 */
@Mapper
public interface NoteMapper {

  /**
   * Newest first. With {@code afterUpdatedAt}/{@code afterId} (the last row of the previous page)
   * it continues right after that row, through the (owner_id, updated_at, id) index. With a search,
   * {@code query} (a LIKE pattern) matches the title or body and {@code words} (the same text as
   * typed) also finds titles with a similar word.
   */
  List<Note> findPageByOwner(
      @Param("ownerId") UUID ownerId,
      @Param("query") @Nullable String query,
      @Param("words") @Nullable String words,
      @Param("afterUpdatedAt") @Nullable Instant afterUpdatedAt,
      @Param("afterId") @Nullable UUID afterId,
      @Param("limit") int limit);

  Optional<Note> findByIdAndOwner(@Param("id") UUID id, @Param("ownerId") UUID ownerId);

  Note insert(
      @Param("ownerId") UUID ownerId, @Param("title") String title, @Param("body") String body);

  /**
   * Optimistic locking: updates only when {@code version} still matches, and returns the new row.
   * Empty when the note is missing, not owned, or was changed by someone else.
   */
  Optional<Note> update(
      @Param("id") UUID id,
      @Param("ownerId") UUID ownerId,
      @Param("title") String title,
      @Param("body") String body,
      @Param("version") long version);

  int delete(@Param("id") UUID id, @Param("ownerId") UUID ownerId);
}

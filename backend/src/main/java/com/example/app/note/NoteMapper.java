package com.example.app.note;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * SQL lives in resources/mapper/NoteMapper.xml. Every statement is scoped by {@code ownerId}, so a
 * user can never read or change someone else's note.
 */
@Mapper
public interface NoteMapper {

  List<Note> findPageByOwner(
      @Param("ownerId") UUID ownerId, @Param("limit") int limit, @Param("offset") long offset);

  long countByOwner(UUID ownerId);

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

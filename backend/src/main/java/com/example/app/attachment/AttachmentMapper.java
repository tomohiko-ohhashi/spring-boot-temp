package com.example.app.attachment;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL lives in resources/mapper/AttachmentMapper.xml; every read is scoped by owner. */
@Mapper
public interface AttachmentMapper {

  List<Attachment> findByNote(@Param("noteId") UUID noteId, @Param("ownerId") UUID ownerId);

  Optional<Attachment> find(
      @Param("id") UUID id, @Param("noteId") UUID noteId, @Param("ownerId") UUID ownerId);

  /** Locks the note row for this transaction; empty if the note is missing or not owned. */
  Optional<Boolean> lockNote(@Param("noteId") UUID noteId, @Param("ownerId") UUID ownerId);

  int countByNote(@Param("noteId") UUID noteId);

  Attachment insert(
      @Param("id") UUID id,
      @Param("noteId") UUID noteId,
      @Param("ownerId") UUID ownerId,
      @Param("fileName") String fileName,
      @Param("contentType") String contentType,
      @Param("sizeBytes") long sizeBytes,
      @Param("objectKey") String objectKey);

  /** Which of these object keys have a row (any owner: used by the storage sweep only). */
  List<String> findExistingObjectKeys(@Param("keys") Collection<String> keys);

  /** Deletes the row and returns its object key; empty if there was no such attachment. */
  Optional<String> delete(
      @Param("id") UUID id, @Param("noteId") UUID noteId, @Param("ownerId") UUID ownerId);
}

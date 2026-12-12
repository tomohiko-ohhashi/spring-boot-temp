package com.example.app.queue;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
interface TaskQueueMapper {

  UUID insert(@Param("type") String type, @Param("payload") String payload);

  /** Locks the next due task, skipping tasks other workers hold. Needs a transaction. */
  Optional<QueuedTask> lockNextDue();

  void delete(@Param("id") UUID id);

  void retryLater(
      @Param("id") UUID id, @Param("error") String error, @Param("delay") Duration delay);

  void markFailed(@Param("id") UUID id, @Param("error") String error);

  int deleteFailedBefore(@Param("cutoff") Instant cutoff);
}

package com.example.app.integration.webhook;

import java.time.Instant;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL lives in resources/mapper/WebhookEventMapper.xml. */
@Mapper
interface WebhookEventMapper {

  /** Records an event id; 0 when it was already there (a repeat). */
  int insertIfNew(
      @Param("source") String source, @Param("eventId") String eventId, @Param("type") String type);

  int deleteReceivedBefore(@Param("cutoff") Instant cutoff);
}

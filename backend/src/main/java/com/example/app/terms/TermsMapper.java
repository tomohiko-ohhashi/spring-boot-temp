package com.example.app.terms;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL lives in resources/mapper/TermsMapper.xml. */
@Mapper
interface TermsMapper {

  /** When the user agreed to {@code version}, if they did. */
  Optional<Instant> findAcceptedAt(@Param("userId") UUID userId, @Param("version") String version);

  /** Records the agreement; agreeing to the same version again keeps the first time. */
  void insert(
      @Param("userId") UUID userId, @Param("version") String version, @Param("now") Instant now);
}

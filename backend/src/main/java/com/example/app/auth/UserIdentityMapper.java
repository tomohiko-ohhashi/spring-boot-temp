package com.example.app.auth;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.jspecify.annotations.Nullable;

/** SQL lives in resources/mapper/UserIdentityMapper.xml. */
@Mapper
interface UserIdentityMapper {

  Optional<UserIdentity> find(@Param("provider") String provider, @Param("subject") String subject);

  /** The user's social logins, by provider. */
  List<UserIdentity> findByUserId(UUID userId);

  void insert(UserIdentity identity);

  /** Remembers a login and the address the provider gave this time. */
  void recordUse(
      @Param("provider") String provider,
      @Param("subject") String subject,
      @Param("email") @Nullable String email,
      @Param("now") Instant now);

  /**
   * @return 1, or 0 when the user has no login with that provider
   */
  int delete(@Param("userId") UUID userId, @Param("provider") String provider);
}

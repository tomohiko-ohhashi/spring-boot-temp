package com.example.app.settings;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SettingMapper {

  List<SettingRow> findAll();

  Optional<SettingRow> find(@Param("key") String key);

  /** First change from the default; 0 when someone else changed it at the same moment. */
  int insert(
      @Param("key") String key,
      @Param("value") String value,
      @Param("updatedBy") UUID updatedBy,
      @Param("now") Instant now);

  /** 0 when the version is not the current one (someone else saved first). */
  int update(
      @Param("key") String key,
      @Param("value") String value,
      @Param("version") long version,
      @Param("updatedBy") UUID updatedBy,
      @Param("now") Instant now);

  /** Back to the default; 0 when the version is not the current one. */
  int delete(@Param("key") String key, @Param("version") long version);
}

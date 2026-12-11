package com.example.app.settings;

import com.example.app.audit.AuditAction;
import com.example.app.audit.AuditLog;
import com.example.app.common.ConflictException;
import com.example.app.common.NotFoundException;
import com.example.app.settings.SettingsDtos.SettingResponse;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** The settings screen: every setting with its value, changes with optimistic locking. */
@Service
class SettingsAdminService {

  private final SettingMapper mapper;
  private final Settings settings;
  private final AuditLog audit;
  private final Clock clock;

  SettingsAdminService(SettingMapper mapper, Settings settings, AuditLog audit, Clock clock) {
    this.mapper = mapper;
    this.settings = settings;
    this.audit = audit;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  List<SettingResponse> list() {
    Map<String, SettingRow> rows =
        mapper.findAll().stream().collect(Collectors.toMap(SettingRow::key, Function.identity()));
    return Arrays.stream(Setting.values())
        .map(setting -> SettingResponse.of(setting, rows.get(setting.key())))
        .toList();
  }

  @Transactional
  SettingResponse change(UUID adminId, String key, String rawValue, @Nullable Long version) {
    Setting setting = setting(key);
    String value = setting.normalize(rawValue);
    String before = current(setting);
    int changed =
        version == null
            ? mapper.insert(key, value, adminId, clock.instant())
            : mapper.update(key, value, version, adminId, clock.instant());
    if (changed == 0) {
      throw stale();
    }
    if (!value.equals(before)) {
      audit
          .event(AuditAction.SETTING_CHANGED)
          .target("setting", key)
          .detail("from", before)
          .detail("to", value)
          .record();
    }
    refreshAfterCommit();
    return SettingResponse.of(setting, mapper.find(key).orElseThrow());
  }

  @Transactional
  SettingResponse reset(String key, long version) {
    Setting setting = setting(key);
    String before = current(setting);
    if (mapper.delete(key, version) == 0) {
      throw stale();
    }
    audit
        .event(AuditAction.SETTING_RESET)
        .target("setting", key)
        .detail("from", before)
        .detail("to", setting.defaultValue())
        .record();
    refreshAfterCommit();
    return SettingResponse.of(setting, null);
  }

  private String current(Setting setting) {
    return mapper.find(setting.key()).map(SettingRow::value).orElse(setting.defaultValue());
  }

  /** This instance sees the new value at once; the others within {@link Settings#REFRESH}. */
  private void refreshAfterCommit() {
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          @Override
          public void afterCommit() {
            settings.refresh();
          }
        });
  }

  private static Setting setting(String key) {
    return Setting.forKey(key).orElseThrow(() -> new NotFoundException("No such setting."));
  }

  private static ConflictException stale() {
    return new ConflictException("Someone else changed this setting. Reload it and try again.");
  }
}

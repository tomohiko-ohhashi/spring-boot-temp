package com.example.app.settings;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Reads the settings. Values are kept in memory and read again at most every {@link #REFRESH}, so
 * checking a setting on every request costs nothing; a change shows at once on the instance that
 * saved it and within {@link #REFRESH} on the others.
 */
@Service
public class Settings {

  /** How stale another instance's copy may get. */
  static final Duration REFRESH = Duration.ofSeconds(30);

  private static final Logger log = LoggerFactory.getLogger(Settings.class);

  private record Snapshot(Map<Setting, String> values, long loadedAt) {}

  private final SettingMapper mapper;
  private volatile @Nullable Snapshot snapshot;

  Settings(SettingMapper mapper) {
    this.mapper = mapper;
  }

  public boolean isOn(Setting setting) {
    require(setting, Setting.Type.BOOLEAN);
    return Boolean.parseBoolean(value(setting));
  }

  public int number(Setting setting) {
    require(setting, Setting.Type.INTEGER);
    return Integer.parseInt(value(setting));
  }

  public String text(Setting setting) {
    require(setting, Setting.Type.TEXT);
    return value(setting);
  }

  /** Forget the copy in memory: the next read loads the table again. */
  void refresh() {
    snapshot = null;
  }

  private String value(Setting setting) {
    Snapshot current = snapshot;
    if (current == null || System.nanoTime() - current.loadedAt() > REFRESH.toNanos()) {
      current = load();
      snapshot = current;
    }
    return current.values().getOrDefault(setting, setting.defaultValue());
  }

  private Snapshot load() {
    Map<Setting, String> values = new EnumMap<>(Setting.class);
    for (SettingRow row : mapper.findAll()) {
      Setting.forKey(row.key())
          .ifPresent(setting -> {
            try {
              values.put(setting, setting.normalize(row.value()));
            } catch (RuntimeException e) {
              // The rules got stricter after it was saved: the default is safer than failing.
              log.warn("Ignoring stored setting {}={}: {}", row.key(), row.value(), e.getMessage());
            }
          });
    }
    return new Snapshot(values, System.nanoTime());
  }

  private static void require(Setting setting, Setting.Type type) {
    if (setting.type() != type) {
      throw new IllegalArgumentException(setting + " is " + setting.type() + ", not " + type);
    }
  }
}

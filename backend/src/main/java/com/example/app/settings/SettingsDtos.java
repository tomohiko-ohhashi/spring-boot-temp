package com.example.app.settings;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Bodies of the settings API. */
public final class SettingsDtos {

  private SettingsDtos() {}

  /**
   * One setting on the admin screen. Values are strings for every type ({@code "true"}, {@code
   * "10"}, text).
   *
   * @param version send it back when changing; null while the setting is at its default
   * @param updatedBy email of who changed it last; null at the default or once they are deleted
   * @param min smallest allowed number (INTEGER only)
   * @param max largest allowed number (INTEGER only)
   * @param maxLength longest allowed text (TEXT only)
   */
  public record SettingResponse(
      String key,
      Setting.Type type,
      String description,
      String value,
      String defaultValue,
      @Schema(types = {"integer", "null"}) @Nullable Long version,
      @Schema(
              types = {"string", "null"},
              format = "date-time")
          @Nullable Instant updatedAt,
      @Schema(types = {"string", "null"}) @Nullable String updatedBy,
      @Schema(types = {"integer", "null"}) @Nullable Integer min,
      @Schema(types = {"integer", "null"}) @Nullable Integer max,
      @Schema(types = {"integer", "null"}) @Nullable Integer maxLength) {

    static SettingResponse of(Setting setting, @Nullable SettingRow row) {
      boolean integer = setting.type() == Setting.Type.INTEGER;
      return new SettingResponse(
          setting.key(),
          setting.type(),
          setting.description(),
          row == null ? setting.defaultValue() : row.value(),
          setting.defaultValue(),
          row == null ? null : row.version(),
          row == null ? null : row.updatedAt(),
          row == null ? null : row.updatedByEmail(),
          integer ? Setting.MIN_INTEGER : null,
          integer ? Setting.MAX_INTEGER : null,
          setting.type() == Setting.Type.TEXT ? Setting.MAX_TEXT_LENGTH : null);
    }
  }

  /**
   * A new value.
   *
   * @param value as a string for every type; checked against the setting's type and range
   * @param version the version that was shown; leave it out while the setting is at its default
   */
  public record SettingChangeRequest(
      @NotNull @Size(max = 2000) String value,
      @Schema(types = {"integer", "null"}) @Nullable @Min(0) Long version) {}

  /** What every page may know, logged in or not. */
  public record PublicSettingsResponse(boolean signUpOpen, String announcement) {}
}

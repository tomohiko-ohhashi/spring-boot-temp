package com.example.app.settings;

import com.example.app.common.ApiPaths;
import com.example.app.settings.SettingsDtos.PublicSettingsResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** The few settings every page needs, before and after login. */
@RestController
@Tag(name = "settings")
public class PublicSettingsController {

  private final Settings settings;

  PublicSettingsController(Settings settings) {
    this.settings = settings;
  }

  @Operation(summary = "Whether sign-up is open, and the announcement to show (no login needed)")
  @GetMapping(ApiPaths.SETTINGS_PUBLIC)
  public PublicSettingsResponse publicSettings() {
    return new PublicSettingsResponse(
        settings.isOn(Setting.SIGN_UP_OPEN), settings.text(Setting.ANNOUNCEMENT));
  }
}

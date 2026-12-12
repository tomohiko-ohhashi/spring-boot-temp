package com.example.app.settings;

import com.example.app.auth.AppUserPrincipal;
import com.example.app.auth.RequirePermission;
import com.example.app.common.ApiPaths;
import com.example.app.settings.SettingsDtos.SettingChangeRequest;
import com.example.app.settings.SettingsDtos.SettingResponse;
import com.example.app.user.Permission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "admin")
@RequirePermission(Permission.SETTINGS_WRITE)
public class SettingsAdminController {

  private final SettingsAdminService service;

  SettingsAdminController(SettingsAdminService service) {
    this.service = service;
  }

  @Operation(summary = "Every setting with its value and default")
  @GetMapping(ApiPaths.ADMIN_SETTINGS)
  public List<SettingResponse> settings() {
    return service.list();
  }

  @Operation(
      summary = "Change a setting",
      description =
          "400 when the value does not fit the setting; 409 when someone else saved first. Other"
              + " instances use the new value within 30 seconds.")
  @PutMapping(ApiPaths.ADMIN_SETTING)
  public SettingResponse changeSetting(
      @AuthenticationPrincipal AppUserPrincipal principal,
      @PathVariable String key,
      @Valid @RequestBody SettingChangeRequest body) {
    return service.change(principal.id(), key, body.value(), body.version());
  }

  @Operation(
      summary = "Put a setting back to its default",
      description = "409 when someone else saved first.")
  @DeleteMapping(ApiPaths.ADMIN_SETTING)
  public SettingResponse resetSetting(
      @PathVariable String key, @RequestParam @Min(0) long version) {
    return service.reset(key, version);
  }
}

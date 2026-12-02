package com.cargem.platform.internal.web;

import com.cargem.identity.api.Permissions;
import com.cargem.platform.api.SettingsPort;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Settings read endpoint (EP-SET-001).
 *
 * <p>Write access arrives with MS-7, together with the audit and optimistic-concurrency handling
 * that a configuration change deserves. Reading is needed now: an operator must be able to see
 * which values are provisional and which decision each is waiting on.
 */
@RestController
@RequestMapping("/api/v1/settings")
public class SettingsController {

  private final SettingsPort settings;

  public SettingsController(SettingsPort settings) {
    this.settings = settings;
  }

  @GetMapping
  @PreAuthorize("hasAuthority('" + Permissions.SETTINGS_VIEW + "')")
  public List<SettingsPort.SettingValue> list(@RequestParam(required = false) String category) {
    if (category != null && !category.isBlank()) {
      return settings.byCategory(category.toUpperCase());
    }
    return settings.all();
  }

  /**
   * The values that are still waiting on a business decision.
   *
   * <p>This exists so that "what have we assumed?" is a question the system can answer, rather than
   * one that requires reading a planning document.
   */
  @GetMapping("/pending-approval")
  @PreAuthorize("hasAuthority('" + Permissions.SETTINGS_VIEW + "')")
  public List<SettingsPort.SettingValue> pendingApproval() {
    return settings.pendingApproval();
  }
}

package com.cargem.crm.internal.web;

import com.cargem.crm.api.CrmDtos;
import com.cargem.crm.internal.service.StageSettingsService;
import com.cargem.identity.api.Permissions;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** ADR-143: the lead board's stage titles and targets in clock hours. */
@RestController
@RequestMapping("/api/v1/crm/stages")
public class StageSettingsController {

  private final StageSettingsService settings;

  public StageSettingsController(StageSettingsService settings) {
    this.settings = settings;
  }

  /** EP-LBC-031: the stages with their titles, targets and versions. */
  @GetMapping
  @PreAuthorize("hasAuthority('" + Permissions.CRM_CONFIGURE + "')")
  public List<CrmDtos.StageSetting> list() {
    return settings.list();
  }

  /** EP-LBC-032: change titles and targets, all or nothing. */
  @PutMapping
  @PreAuthorize("hasAuthority('" + Permissions.CRM_CONFIGURE + "')")
  public List<CrmDtos.StageSetting> update(@RequestBody CrmDtos.StageSettingsUpdate request) {
    return settings.update(request);
  }
}

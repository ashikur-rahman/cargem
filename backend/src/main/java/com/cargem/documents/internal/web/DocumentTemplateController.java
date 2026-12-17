package com.cargem.documents.internal.web;

import com.cargem.documents.api.TemplateDtos;
import com.cargem.documents.internal.service.DocumentTemplateService;
import com.cargem.identity.api.Permissions;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Document and message templates in Document Settings (ADR-121, EP-DOC-001…005). Reading and
 * previewing need {@code documents.read_templates}; creating and editing need {@code
 * documents.manage_templates} (DOC-R-25).
 */
@RestController
@RequestMapping("/api/v1/document-templates")
public class DocumentTemplateController {

  private static final String READ = "hasAuthority('" + Permissions.DOCUMENTS_READ_TEMPLATES + "')";
  private static final String MANAGE =
      "hasAuthority('" + Permissions.DOCUMENTS_MANAGE_TEMPLATES + "')";

  private final DocumentTemplateService templates;

  public DocumentTemplateController(DocumentTemplateService templates) {
    this.templates = templates;
  }

  @GetMapping
  @PreAuthorize(READ)
  public TemplateDtos.Catalogue list() {
    return templates.catalogue();
  }

  @GetMapping("/{id}")
  @PreAuthorize(READ)
  public TemplateDtos.Detail detail(@PathVariable long id) {
    return templates.detail(id);
  }

  @PostMapping
  @PreAuthorize(MANAGE)
  public TemplateDtos.Detail create(@Valid @RequestBody TemplateDtos.Create body) {
    return templates.create(body);
  }

  @PatchMapping("/{id}")
  @PreAuthorize(MANAGE)
  public TemplateDtos.Detail update(
      @PathVariable long id, @Valid @RequestBody TemplateDtos.Update body) {
    return templates.update(id, body);
  }

  @GetMapping("/{id}/versions")
  @PreAuthorize(READ)
  public TemplateDtos.History versions(@PathVariable long id) {
    return templates.history(id);
  }

  @PostMapping("/{id}/preview")
  @PreAuthorize(READ)
  public TemplateDtos.Preview preview(
      @PathVariable long id, @Valid @RequestBody TemplateDtos.PreviewRequest body) {
    return templates.preview(id, body);
  }
}

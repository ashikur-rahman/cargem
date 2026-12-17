package com.cargem.documents.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * The document and message template catalogue (M-CUSTOMER-DOCUMENTS §4, ADR-121, EP-DOC-001…005).
 */
public final class TemplateDtos {

  private TemplateDtos() {}

  /** What a field accepts and how its value is written into the text (§4.3). */
  public enum FieldType {
    TEXT,
    MULTILINE,
    MONEY,
    INTEGER,
    PERCENT,
    DATE,
    CHOICE
  }

  /** Who fills a field: the platform, or the salesperson before sending. */
  public enum FieldSource {
    SYSTEM,
    STAFF
  }

  /**
   * One typed field of a template version. Only STAFF fields are declared; SYSTEM ones are fixed.
   */
  public record Field(
      @NotBlank @Pattern(regexp = "^[a-z][A-Za-z0-9]{0,39}$") String key,
      @NotBlank @Size(max = 80) String label,
      @NotNull FieldType type,
      boolean required,
      @Size(max = 200) String help,
      List<@NotBlank @Size(max = 80) String> choices,
      Long min,
      Long max) {}

  /** A field the platform fills, offered to template authors with a sample for the preview. */
  public record SystemField(String key, String label, String sample) {}

  /** The editable content of a version. Saving it creates the next version. */
  public record Content(
      @Size(max = 200) String subject,
      @NotBlank @Size(max = 20000) String body,
      @NotNull @Valid @Size(max = 30) List<Field> fields,
      boolean acknowledgementRequired,
      boolean signatureRequired,
      @Size(max = 1000) String consentText,
      @Min(1) @Max(90) Integer linkValidDays,
      boolean mandatory,
      @Size(max = 300) String changeNote) {}

  public record Version(
      int versionNo,
      String subject,
      String body,
      List<Field> fields,
      boolean acknowledgementRequired,
      boolean signatureRequired,
      String consentText,
      Integer linkValidDays,
      boolean mandatory,
      String changeNote,
      Instant createdAt,
      String createdBy) {}

  public record Summary(
      long id,
      String code,
      String name,
      String description,
      String category,
      String kind,
      String triggerCode,
      boolean active,
      String unavailableReason,
      int versionNo,
      Instant updatedAt) {}

  /** EP-DOC-001. */
  public record Catalogue(List<Summary> templates) {}

  public record Detail(
      long id,
      String code,
      String name,
      String description,
      String category,
      String kind,
      String triggerCode,
      boolean active,
      String unavailableReason,
      long version,
      String deliveryTemplateCode,
      Version current,
      List<SystemField> systemFields) {}

  /** EP-DOC-002. */
  public record Create(
      @NotBlank @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,39}$") String code,
      @NotBlank @Size(max = 120) String name,
      @Size(max = 500) String description,
      @NotBlank String category,
      @NotBlank @Pattern(regexp = "^(DOCUMENT|MESSAGE)$") String kind,
      @NotNull @Valid Content content) {}

  /** EP-DOC-003. A null part is left as it is; a content creates a new version. */
  public record Update(
      @NotNull Long version,
      @Size(max = 120) String name,
      @Size(max = 500) String description,
      Boolean active,
      @Valid Content content) {}

  /** EP-DOC-004. Newest first. */
  public record History(List<Version> versions) {}

  /**
   * EP-DOC-005. Without {@code content} the current version is previewed; with it, the unsaved
   * draft. {@code values} are the staff fields as typed.
   */
  public record PreviewRequest(@Valid Content content, Map<String, String> values) {}

  public record Problem(String field, String message) {}

  /**
   * The text as the customer would receive it. {@code complete} is true only when a send would
   * succeed (TPL-R-5); {@code problems} name each field that stops it.
   */
  public record Preview(
      String subject,
      String html,
      String text,
      List<Block> blocks,
      boolean complete,
      List<Problem> problems) {}

  /**
   * A run of text in a rendered document. {@code missing} marks a field still to complete (shown
   * only in a preview). Screens draw these as elements, never as HTML (AGENTS §6.7).
   */
  public record Span(String text, boolean bold, boolean missing) {}

  /**
   * One block of a rendered document: a {@code HEADING} (one item), a {@code PARAGRAPH} (one item
   * per line) or {@code BULLETS} (one item per bullet). Each item is a list of spans.
   */
  public record Block(String kind, List<List<Span>> items) {}
}

package com.cargem.documents.internal.service;

import com.cargem.audit.api.AuditAction;
import com.cargem.audit.api.AuditPort;
import com.cargem.documents.api.TemplateDtos;
import com.cargem.documents.api.TemplateDtos.Field;
import com.cargem.identity.api.IdentityPort;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The template catalogue (ADR-121, EP-DOC-001…005). Every query names the caller's dealership.
 * Saving content inserts the next immutable version; the current one is the highest number.
 */
@Service
public class DocumentTemplateService {

  static final Set<String> CATEGORIES =
      Set.of(
          "CANCELLATION",
          "ORDER_FORM",
          "INVOICE",
          "AGREEMENT",
          "FINANCE",
          "TERMS",
          "INFORMATION",
          "DISCLOSURE",
          "RECEIPT",
          "NOTIFICATION",
          "REQUEST");

  private static final TypeReference<List<Field>> FIELD_LIST = new TypeReference<>() {};

  private final JdbcTemplate jdbc;
  private final IdentityPort identity;
  private final AuditPort audit;
  private final ObjectMapper json;

  public DocumentTemplateService(
      JdbcTemplate jdbc, IdentityPort identity, AuditPort audit, ObjectMapper json) {
    this.jdbc = jdbc;
    this.identity = identity;
    this.audit = audit;
    this.json = json;
  }

  private IdentityPort.CurrentUser me() {
    return identity.currentUser().orElseThrow();
  }

  // ---------------------------------------------------------------- reading

  /** EP-DOC-001. The first visit of a dealership seeds the starter catalogue (TPL-R-8). */
  @Transactional
  public TemplateDtos.Catalogue catalogue() {
    long d = me().dealershipId();
    ensureSeeded(d);
    List<TemplateDtos.Summary> list =
        jdbc.query(
            """
            SELECT t.id, t.code, t.name, t.description, t.category, t.kind, t.trigger_code,
                   t.is_active, t.unavailable_reason, t.updated_at,
                   (SELECT max(v.version_no) FROM document_template_versions v WHERE v.template_id = t.id) AS version_no
              FROM document_templates t
             WHERE t.dealership_id = ?
             ORDER BY t.kind, t.name
            """,
            (rs, i) ->
                new TemplateDtos.Summary(
                    rs.getLong("id"),
                    rs.getString("code"),
                    rs.getString("name"),
                    rs.getString("description"),
                    rs.getString("category"),
                    rs.getString("kind"),
                    rs.getString("trigger_code"),
                    rs.getBoolean("is_active"),
                    rs.getString("unavailable_reason"),
                    rs.getInt("version_no"),
                    rs.getTimestamp("updated_at").toInstant()),
            d);
    return new TemplateDtos.Catalogue(list);
  }

  /** EP-DOC-001 (one). */
  @Transactional
  public TemplateDtos.Detail detail(long id) {
    long d = me().dealershipId();
    ensureSeeded(d);
    return detailOf(d, id);
  }

  /** EP-DOC-004. Newest first. */
  @Transactional(readOnly = true)
  public TemplateDtos.History history(long id) {
    long d = me().dealershipId();
    requireTemplate(d, id);
    return new TemplateDtos.History(versions(d, id, false));
  }

  // ---------------------------------------------------------------- writing

  /** EP-DOC-002. */
  @Transactional
  public TemplateDtos.Detail create(TemplateDtos.Create body) {
    var me = me();
    long d = me.dealershipId();
    ensureSeeded(d);
    if (!CATEGORIES.contains(body.category())) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "Choose a known category.");
    }
    Integer taken =
        jdbc.queryForObject(
            "SELECT count(*) FROM document_templates WHERE dealership_id = ? AND code = ?",
            Integer.class,
            d,
            body.code());
    if (taken != null && taken > 0) {
      throw new DomainException(
          ErrorCode.VALIDATION_FAILED, "A template with the code " + body.code() + " exists.");
    }
    requireValid(body.kind(), body.content());
    Long id =
        jdbc.queryForObject(
            """
            INSERT INTO document_templates (dealership_id, code, name, description, category, kind)
            VALUES (?, ?, ?, ?, ?, ?) RETURNING id
            """,
            Long.class,
            d,
            body.code(),
            body.name().strip(),
            blankToNull(body.description()),
            body.category(),
            body.kind());
    insertVersion(d, id, 1, body.content(), me.id());
    audit.record(
        AuditAction.DOCUMENT_TEMPLATE_CREATED,
        "DOCUMENT_TEMPLATE",
        id,
        null,
        null,
        Map.of("code", body.code(), "versionNo", 1));
    return detailOf(d, id);
  }

  /** EP-DOC-003. A content change is a new version; name, description and active are in place. */
  @Transactional
  public TemplateDtos.Detail update(long id, TemplateDtos.Update body) {
    var me = me();
    long d = me.dealershipId();
    Map<String, Object> row =
        jdbc
            .queryForList(
                "SELECT kind, version FROM document_templates WHERE id = ? AND dealership_id = ?"
                    + " FOR UPDATE",
                id,
                d)
            .stream()
            .findFirst()
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND));
    if (((Number) row.get("version")).longValue() != body.version()) {
      throw new DomainException(ErrorCode.VERSION_CONFLICT);
    }
    Map<String, Object> changed = new LinkedHashMap<>();
    if (body.name() != null && !body.name().isBlank()) {
      jdbc.update("UPDATE document_templates SET name = ? WHERE id = ?", body.name().strip(), id);
      changed.put("name", true);
    }
    if (body.description() != null) {
      jdbc.update(
          "UPDATE document_templates SET description = ? WHERE id = ?",
          blankToNull(body.description()),
          id);
      changed.put("description", true);
    }
    if (body.active() != null) {
      jdbc.update("UPDATE document_templates SET is_active = ? WHERE id = ?", body.active(), id);
      changed.put("active", body.active());
    }
    if (body.content() != null) {
      requireValid((String) row.get("kind"), body.content());
      Integer last =
          jdbc.queryForObject(
              "SELECT max(version_no) FROM document_template_versions WHERE template_id = ?",
              Integer.class,
              id);
      int next = (last == null ? 0 : last) + 1;
      insertVersion(d, id, next, body.content(), me.id());
      changed.put("versionNo", next);
    }
    if (!changed.isEmpty()) {
      jdbc.update(
          "UPDATE document_templates SET version = version + 1, updated_at = now() WHERE id = ?",
          id);
      audit.record(
          AuditAction.DOCUMENT_TEMPLATE_CHANGED, "DOCUMENT_TEMPLATE", id, null, null, changed);
    }
    return detailOf(d, id);
  }

  /**
   * EP-DOC-005. Renders the draft, or the current version, with the sample system values and the
   * staff values typed so far. {@code complete} matches what a send would decide (TPL-R-5).
   */
  @Transactional(readOnly = true)
  public TemplateDtos.Preview preview(long id, TemplateDtos.PreviewRequest body) {
    long d = me().dealershipId();
    String kind = requireTemplate(d, id);
    TemplateDtos.Content content =
        body.content() != null ? body.content() : asContent(versions(d, id, true).get(0));
    List<String> definition = definitionProblems(kind, content);
    TemplateEngine.Checked checked = TemplateEngine.check(content.fields(), body.values());
    var r =
        TemplateEngine.resolver(
            TemplateEngine.sampleSystemValues(), content.fields(), checked.values(), true);
    List<TemplateDtos.Problem> problems = new ArrayList<>();
    definition.forEach(p -> problems.add(new TemplateDtos.Problem(null, p)));
    problems.addAll(checked.problems());
    return new TemplateDtos.Preview(
        TemplateEngine.renderLine(content.subject(), r),
        TemplateEngine.renderHtml(content.body(), r),
        TemplateEngine.renderText(content.body(), r),
        TemplateEngine.renderBlocks(content.body(), r),
        problems.isEmpty(),
        problems);
  }

  // ---------------------------------------------------------------- internals

  private static List<String> definitionProblems(String kind, TemplateDtos.Content c) {
    return TemplateEngine.validateDefinition(
        kind,
        c.subject(),
        c.body(),
        c.consentText(),
        c.fields(),
        c.acknowledgementRequired(),
        c.signatureRequired(),
        c.linkValidDays());
  }

  private static void requireValid(String kind, TemplateDtos.Content c) {
    List<String> problems = definitionProblems(kind, c);
    if (!problems.isEmpty()) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, String.join(" ", problems));
    }
  }

  private String requireTemplate(long d, long id) {
    return jdbc
        .queryForList(
            "SELECT kind FROM document_templates WHERE id = ? AND dealership_id = ?",
            String.class,
            id,
            d)
        .stream()
        .findFirst()
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND));
  }

  private void insertVersion(long d, long templateId, int no, TemplateDtos.Content c, Long by) {
    jdbc.update(
        """
        INSERT INTO document_template_versions
            (dealership_id, template_id, version_no, subject, body, fields, acknowledgement_required,
             signature_required, consent_text, link_valid_days, is_mandatory, change_note, created_by)
        VALUES (?, ?, ?, ?, ?, ?::jsonb, ?, ?, ?, ?, ?, ?, ?)
        """,
        d,
        templateId,
        no,
        blankToNull(c.subject()),
        c.body().replace("\r\n", "\n"),
        writeFields(c.fields()),
        c.acknowledgementRequired(),
        c.signatureRequired(),
        blankToNull(c.consentText()),
        "MESSAGE".equals(kindOf(templateId)) ? null : c.linkValidDays(),
        c.mandatory(),
        blankToNull(c.changeNote()),
        by);
  }

  private String kindOf(long templateId) {
    return jdbc.queryForObject(
        "SELECT kind FROM document_templates WHERE id = ?", String.class, templateId);
  }

  private TemplateDtos.Detail detailOf(long d, long id) {
    List<TemplateDtos.Detail> found =
        jdbc.query(
            """
            SELECT t.id, t.code, t.name, t.description, t.category, t.kind, t.trigger_code,
                   t.is_active, t.unavailable_reason, t.version, dt.code AS delivery_code
              FROM document_templates t
              LEFT JOIN document_templates dt ON dt.id = t.delivery_template_id
             WHERE t.id = ? AND t.dealership_id = ?
            """,
            (rs, i) ->
                new TemplateDtos.Detail(
                    rs.getLong("id"),
                    rs.getString("code"),
                    rs.getString("name"),
                    rs.getString("description"),
                    rs.getString("category"),
                    rs.getString("kind"),
                    rs.getString("trigger_code"),
                    rs.getBoolean("is_active"),
                    rs.getString("unavailable_reason"),
                    rs.getLong("version"),
                    rs.getString("delivery_code"),
                    null,
                    TemplateEngine.SYSTEM_FIELDS),
            id,
            d);
    if (found.isEmpty()) {
      throw new DomainException(ErrorCode.NOT_FOUND);
    }
    TemplateDtos.Detail t = found.get(0);
    TemplateDtos.Version current = versions(d, id, true).get(0);
    return new TemplateDtos.Detail(
        t.id(),
        t.code(),
        t.name(),
        t.description(),
        t.category(),
        t.kind(),
        t.triggerCode(),
        t.active(),
        t.unavailableReason(),
        t.version(),
        t.deliveryTemplateCode(),
        current,
        t.systemFields());
  }

  private List<TemplateDtos.Version> versions(long d, long templateId, boolean latestOnly) {
    List<Long> authors = new ArrayList<>();
    List<Object[]> raw = new ArrayList<>();
    jdbc.query(
        "SELECT * FROM document_template_versions WHERE template_id = ? AND dealership_id = ?"
            + " ORDER BY version_no DESC"
            + (latestOnly ? " LIMIT 1" : ""),
        rs -> {
          Long by = rs.getObject("created_by") == null ? null : rs.getLong("created_by");
          if (by != null) {
            authors.add(by);
          }
          raw.add(new Object[] {version(rs, null), by});
        },
        templateId,
        d);
    Map<Long, String> names = authors.isEmpty() ? Map.of() : identity.displayNames(authors, d);
    List<TemplateDtos.Version> out = new ArrayList<>();
    for (Object[] r : raw) {
      TemplateDtos.Version v = (TemplateDtos.Version) r[0];
      Long by = (Long) r[1];
      String name = by == null ? "Starter catalogue" : names.getOrDefault(by, "A former colleague");
      out.add(
          new TemplateDtos.Version(
              v.versionNo(),
              v.subject(),
              v.body(),
              v.fields(),
              v.acknowledgementRequired(),
              v.signatureRequired(),
              v.consentText(),
              v.linkValidDays(),
              v.mandatory(),
              v.changeNote(),
              v.createdAt(),
              name));
    }
    return out;
  }

  private TemplateDtos.Version version(ResultSet rs, String author) throws SQLException {
    int days = rs.getInt("link_valid_days");
    boolean noDays = rs.wasNull();
    return new TemplateDtos.Version(
        rs.getInt("version_no"),
        rs.getString("subject"),
        rs.getString("body"),
        readFields(rs.getString("fields")),
        rs.getBoolean("acknowledgement_required"),
        rs.getBoolean("signature_required"),
        rs.getString("consent_text"),
        noDays ? null : days,
        rs.getBoolean("is_mandatory"),
        rs.getString("change_note"),
        rs.getTimestamp("created_at").toInstant(),
        author);
  }

  private static TemplateDtos.Content asContent(TemplateDtos.Version v) {
    return new TemplateDtos.Content(
        v.subject(),
        v.body(),
        v.fields(),
        v.acknowledgementRequired(),
        v.signatureRequired(),
        v.consentText(),
        v.linkValidDays(),
        v.mandatory(),
        v.changeNote());
  }

  private String writeFields(List<Field> fields) {
    try {
      return json.writeValueAsString(fields);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("fields could not be written", ex);
    }
  }

  private List<Field> readFields(String text) {
    try {
      return json.readValue(text, FIELD_LIST);
    } catch (JsonProcessingException ex) {
      throw new IllegalStateException("stored template fields are unreadable", ex);
    }
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.strip();
  }

  /**
   * Seeds the starter catalogue for a dealership that has none (TPL-R-8). The advisory lock keeps
   * two first visits from seeding twice; the unique code makes a repeat harmless anyway.
   */
  void ensureSeeded(long d) {
    Integer count =
        jdbc.queryForObject(
            "SELECT count(*) FROM document_templates WHERE dealership_id = ?", Integer.class, d);
    if (count != null && count > 0) {
      return;
    }
    jdbc.queryForList("SELECT pg_advisory_xact_lock(7410021, ?::int)", d);
    count =
        jdbc.queryForObject(
            "SELECT count(*) FROM document_templates WHERE dealership_id = ?", Integer.class, d);
    if (count != null && count > 0) {
      return;
    }
    Map<String, Long> ids = new LinkedHashMap<>();
    for (StarterCatalogue.Starter s : StarterCatalogue.ALL) {
      Long id =
          jdbc.queryForObject(
              """
              INSERT INTO document_templates
                  (dealership_id, code, name, description, category, kind, trigger_code, unavailable_reason)
              VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
              """,
              Long.class,
              d,
              s.code(),
              s.name(),
              s.description(),
              s.category(),
              s.kind(),
              s.trigger(),
              s.unavailableReason());
      ids.put(s.code(), id);
      insertVersion(
          d,
          id,
          1,
          new TemplateDtos.Content(
              s.subject(),
              s.body(),
              s.fields(),
              s.acknowledgement(),
              s.signature(),
              s.consent(),
              s.linkDays(),
              false,
              "Starter template"),
          null);
    }
    for (StarterCatalogue.Starter s : StarterCatalogue.ALL) {
      if (s.deliveryCode() != null) {
        jdbc.update(
            "UPDATE document_templates SET delivery_template_id = ? WHERE id = ?",
            ids.get(s.deliveryCode()),
            ids.get(s.code()));
      }
    }
  }
}

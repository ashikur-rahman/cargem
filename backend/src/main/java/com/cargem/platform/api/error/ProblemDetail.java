package com.cargem.platform.api.error;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;

/**
 * RFC 9457 problem detail with the Cargem extensions: a stable {@code code}, the correlation {@code
 * requestId}, and field-level validation errors.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ProblemDetail(
    String type,
    String title,
    int status,
    String code,
    String detail,
    String instance,
    String requestId,
    Instant timestamp,
    List<FieldError> fieldErrors,
    List<UnmetRequirement> unmetRequirements) {

  public static ProblemDetail of(
      ErrorCode code, String detail, String instance, String requestId, List<FieldError> errors) {
    return new ProblemDetail(
        "https://cargem.local/problems/" + code.code().toLowerCase().replace('_', '-'),
        titleOf(code),
        code.status(),
        code.code(),
        detail != null ? detail : code.defaultDetail(),
        instance,
        requestId,
        Instant.now(),
        errors == null ? List.of() : errors,
        List.of());
  }

  public static ProblemDetail withRequirements(
      ErrorCode code,
      String detail,
      String instance,
      String requestId,
      List<UnmetRequirement> unmet) {
    return new ProblemDetail(
        "https://cargem.local/problems/" + code.code().toLowerCase().replace('_', '-'),
        titleOf(code),
        code.status(),
        code.code(),
        detail,
        instance,
        requestId,
        Instant.now(),
        List.of(),
        unmet);
  }

  private static String titleOf(ErrorCode code) {
    String[] words = code.code().toLowerCase().split("_");
    StringBuilder sb = new StringBuilder();
    for (String w : words) {
      if (!sb.isEmpty()) sb.append(' ');
      sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
    }
    return sb.toString();
  }

  /** A specific guard that a lifecycle command failed to satisfy. */
  public record UnmetRequirement(String code, String message) {}
}

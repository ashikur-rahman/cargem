package com.cargem.platform.api.error;

import java.util.List;

/** A single field-level validation failure, surfaced in the problem detail. */
public record FieldError(String field, String message) {

  public static List<FieldError> none() {
    return List.of();
  }
}

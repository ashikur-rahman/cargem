package com.cargem.platform.api;

import java.util.List;
import java.util.Optional;

/**
 * Typed access to runtime settings.
 *
 * <p>Business code never reads {@code system_settings} directly. It asks for a typed value, which
 * keeps parsing and defaults in one place and makes it obvious at the call site that a value is
 * provisional when it is.
 */
public interface SettingsPort {

  int getInt(String key);

  boolean getBoolean(String key);

  String getString(String key);

  Optional<String> findString(String key);

  List<String> getStringList(String key);

  /** The full picture of a setting, including whether it still awaits approval. */
  SettingValue get(String key);

  /** Every setting in a category, for the administration screen. */
  List<SettingValue> byCategory(String category);

  /** Every setting, ordered by category then key. */
  List<SettingValue> all();

  /** Settings whose business decision has not been made yet, with the decision they wait on. */
  List<SettingValue> pendingApproval();

  /**
   * A setting as the API sees it.
   *
   * @param secret true when the value must never be returned in clear text
   */
  record SettingValue(
      String key,
      String value,
      String valueType,
      String category,
      String description,
      boolean secret,
      boolean pendingApproval,
      String decisionRef,
      String approvedAt,
      String updatedAt,
      long version) {}
}

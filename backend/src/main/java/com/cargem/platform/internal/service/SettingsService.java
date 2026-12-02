package com.cargem.platform.internal.service;

import com.cargem.platform.api.SettingsPort;
import com.cargem.platform.internal.domain.SystemSetting;
import com.cargem.platform.internal.repo.SystemSettingRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads settings.
 *
 * <p>Missing or malformed values fail loudly rather than silently defaulting: a typo in a key is a
 * deployment error that should be visible immediately, not a business rule that quietly changes
 * meaning. The only defaults are the ones seeded by migration.
 */
@Service
public class SettingsService implements SettingsPort {

  private final SystemSettingRepository repository;

  public SettingsService(SystemSettingRepository repository) {
    this.repository = repository;
  }

  @Override
  @Transactional(readOnly = true)
  public int getInt(String key) {
    String raw = required(key).getValue();
    try {
      return Integer.parseInt(raw.trim());
    } catch (NumberFormatException ex) {
      throw new IllegalStateException("Setting " + key + " is not a valid integer: " + raw, ex);
    }
  }

  @Override
  @Transactional(readOnly = true)
  public boolean getBoolean(String key) {
    String raw = required(key).getValue().trim();
    if ("true".equalsIgnoreCase(raw)) return true;
    if ("false".equalsIgnoreCase(raw)) return false;
    throw new IllegalStateException("Setting " + key + " is not a valid boolean: " + raw);
  }

  @Override
  @Transactional(readOnly = true)
  public String getString(String key) {
    return required(key).getValue();
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<String> findString(String key) {
    return repository.findById(key).map(SystemSetting::getValue);
  }

  @Override
  @Transactional(readOnly = true)
  public List<String> getStringList(String key) {
    String raw = required(key).getValue().trim();
    if (raw.isEmpty()) {
      return List.of();
    }
    // Stored as a JSON array of strings. Parsed without Jackson to keep this class dependency-free;
    // the format is constrained by migration seed and validated on write.
    if (!raw.startsWith("[") || !raw.endsWith("]")) {
      throw new IllegalStateException("Setting " + key + " is not a JSON array: " + raw);
    }
    String body = raw.substring(1, raw.length() - 1).trim();
    if (body.isEmpty()) {
      return List.of();
    }
    return java.util.Arrays.stream(body.split(","))
        .map(String::trim)
        .map(
            s ->
                s.startsWith("\"") && s.endsWith("\"") && s.length() >= 2
                    ? s.substring(1, s.length() - 1)
                    : s)
        .filter(s -> !s.isEmpty())
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public SettingValue get(String key) {
    return toView(required(key));
  }

  @Override
  @Transactional(readOnly = true)
  public List<SettingValue> byCategory(String category) {
    return repository.findAllByOrderByCategoryAscKeyAsc().stream()
        .filter(s -> s.getCategory().equals(category))
        .map(this::toView)
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public List<SettingValue> all() {
    return repository.findAllByOrderByCategoryAscKeyAsc().stream().map(this::toView).toList();
  }

  @Override
  @Transactional(readOnly = true)
  public List<SettingValue> pendingApproval() {
    return repository.findByPendingApprovalTrueOrderByDecisionRefAscKeyAsc().stream()
        .map(this::toView)
        .toList();
  }

  private SystemSetting required(String key) {
    return repository
        .findById(key)
        .orElseThrow(() -> new IllegalStateException("Setting '" + key + "' is not defined"));
  }

  private SettingValue toView(SystemSetting setting) {
    return new SettingValue(
        setting.getKey(),
        // A secret is never exposed, not even to an administrator reading the screen.
        setting.isSecret() ? "********" : setting.getValue(),
        setting.getValueType(),
        setting.getCategory(),
        setting.getDescription(),
        setting.isSecret(),
        setting.isPendingApproval(),
        setting.getDecisionRef(),
        setting.getApprovedAt() == null ? null : setting.getApprovedAt().toString(),
        setting.getUpdatedAt().toString(),
        setting.getVersion());
  }
}

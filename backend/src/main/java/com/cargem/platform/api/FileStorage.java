package com.cargem.platform.api;

import java.io.InputStream;
import java.util.Optional;
import java.util.UUID;

/**
 * The one place file content is kept and read (ADR-031, AGENTS.md §6.4). Content is checked by its
 * magic bytes, never its name or declared type; images are re-encoded so EXIF and GPS data are
 * dropped; the storage key is random and never derived from the uploaded name. Reading goes through
 * the owning module's permission check and audit — this interface decides nothing about who may see
 * a file.
 */
public interface FileStorage {

  /** The types accepted anywhere: JPEG, PNG and PDF (ADR-124). */
  enum Kind {
    JPEG("image/jpeg", "jpg"),
    PNG("image/png", "png"),
    PDF("application/pdf", "pdf");

    private final String mime;
    private final String extension;

    Kind(String mime, String extension) {
      this.mime = mime;
      this.extension = extension;
    }

    public String mime() {
      return mime;
    }

    public String extension() {
      return extension;
    }
  }

  /** A stored file's record. */
  record Stored(
      long id,
      UUID publicId,
      String originalFilename,
      String mimeDetected,
      long sizeBytes,
      String checksumSha256) {}

  /**
   * Checks, cleans and stores {@code content} for a dealership in the caller's transaction. {@code
   * uploadedBy} is null only for a customer upload through a link. Refuses with {@code
   * UNSUPPORTED_FILE_TYPE} for anything that is not a readable JPEG, PNG or PDF, and with a
   * validation error when it is empty or too large.
   */
  Stored store(
      long dealershipId,
      byte[] content,
      String originalFilename,
      String declaredType,
      Long uploadedBy);

  /** The record of a stored file, if it exists and is not deleted. */
  Optional<Stored> find(long id);

  /** Opens the stored bytes; the caller closes the stream. */
  InputStream open(long id);
}

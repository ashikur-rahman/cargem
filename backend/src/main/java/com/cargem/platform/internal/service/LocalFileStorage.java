package com.cargem.platform.internal.service;

import com.cargem.platform.api.FileStorage;
import com.cargem.platform.api.error.DomainException;
import com.cargem.platform.api.error.ErrorCode;
import com.cargem.platform.config.CargemProperties;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * {@link FileStorage} on a local volume (ADR-031: the development and single-host implementation;
 * an S3-compatible one is chosen by environment once hosting is decided, OD-009). Files live under
 * {@code cargem.storage.root}, outside the web root and never served by Caddy.
 */
@Service
public class LocalFileStorage implements FileStorage {

  private static final Logger log = LoggerFactory.getLogger(LocalFileStorage.class);

  /** Larger images are refused before decoding, so a small file cannot expand into gigabytes. */
  private static final long MAX_PIXELS = 60_000_000L;

  private static final SecureRandom RANDOM = new SecureRandom();

  private final JdbcTemplate jdbc;
  private final Path root;
  private final long maxBytes;

  public LocalFileStorage(JdbcTemplate jdbc, CargemProperties properties) {
    this.jdbc = jdbc;
    CargemProperties.Storage storage = properties.storage();
    this.root =
        Path.of(storage == null || storage.root() == null ? "./data/uploads" : storage.root())
            .toAbsolutePath()
            .normalize();
    this.maxBytes = storage == null || storage.maxBytes() <= 0 ? 20_971_520L : storage.maxBytes();
  }

  @Override
  public Stored store(
      long dealershipId,
      byte[] content,
      String originalFilename,
      String declaredType,
      Long uploadedBy) {
    requireSize(content);
    return keep(
        dealershipId,
        content,
        sniff(content),
        originalFilename,
        declaredType,
        uploadedBy,
        uploadedBy == null ? "CUSTOMER_LINK" : "STAFF");
  }

  @Override
  public Stored storeReceived(
      long dealershipId, byte[] content, String originalFilename, String declaredType) {
    requireSize(content);
    return keep(
        dealershipId,
        content,
        sniffReceived(content),
        originalFilename,
        declaredType,
        null,
        "WHATSAPP");
  }

  private void requireSize(byte[] content) {
    if (content == null || content.length == 0) {
      throw new DomainException(ErrorCode.VALIDATION_FAILED, "The file is empty");
    }
    if (content.length > maxBytes) {
      throw new DomainException(ErrorCode.FILE_TOO_LARGE, "The file is larger than 20 MB");
    }
  }

  private Stored keep(
      long dealershipId,
      byte[] content,
      Kind kind,
      String originalFilename,
      String declaredType,
      Long uploadedBy,
      String via) {
    byte[] clean = kind == Kind.JPEG || kind == Kind.PNG ? reencode(content, kind) : content;
    if (clean.length > maxBytes) {
      throw new DomainException(ErrorCode.FILE_TOO_LARGE, "The file is larger than 20 MB");
    }
    String key = newKey();
    Path target = pathOf(key);
    try {
      Files.createDirectories(target.getParent());
      Path temp = Files.createTempFile(target.getParent(), "up-", ".part");
      Files.write(temp, clean);
      Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
    } catch (IOException ex) {
      throw new UncheckedIOException("Could not store the file", ex);
    }
    // A rolled-back upload leaves no orphan behind.
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
              if (status != STATUS_COMMITTED) {
                try {
                  Files.deleteIfExists(target);
                } catch (IOException ignored) {
                  // Best effort: an orphan has no database row, so it is unreachable.
                }
              }
            }
          });
    }
    String name = safeName(originalFilename, kind);
    String checksum = sha256(clean);
    String declared =
        declaredType == null || declaredType.isBlank()
            ? "application/octet-stream"
            : declaredType.strip();
    Long id =
        jdbc.queryForObject(
            "INSERT INTO stored_files (dealership_id, storage_key, original_filename, mime_declared, mime_detected,"
                + " size_bytes, checksum_sha256, uploaded_by, uploaded_via)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
            Long.class,
            dealershipId,
            key,
            name,
            declared.length() > 120 ? declared.substring(0, 120) : declared,
            kind.mime(),
            (long) clean.length,
            checksum,
            uploadedBy,
            via);
    return find(id).orElseThrow();
  }

  @Override
  public Optional<Stored> find(long id) {
    return jdbc
        .query(
            "SELECT id, public_id, original_filename, mime_detected, size_bytes, checksum_sha256"
                + " FROM stored_files WHERE id = ? AND deleted_at IS NULL",
            (rs, i) ->
                new Stored(
                    rs.getLong("id"),
                    rs.getObject("public_id", UUID.class),
                    rs.getString("original_filename"),
                    rs.getString("mime_detected"),
                    rs.getLong("size_bytes"),
                    rs.getString("checksum_sha256")),
            id)
        .stream()
        .findFirst();
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void erase(long id) {
    List<String> keys =
        jdbc.queryForList(
            "DELETE FROM stored_files WHERE id = ? RETURNING storage_key", String.class, id);
    for (String key : keys) {
      Path file = pathOf(key);
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              try {
                Files.deleteIfExists(file);
              } catch (IOException ex) {
                log.error("An erased file is still on the disk: {}", key);
              }
            }
          });
    }
  }

  @Override
  public InputStream open(long id) {
    String key =
        jdbc
            .queryForList(
                "SELECT storage_key FROM stored_files WHERE id = ? AND deleted_at IS NULL",
                String.class,
                id)
            .stream()
            .findFirst()
            .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "File not found"));
    try {
      return Files.newInputStream(pathOf(key));
    } catch (IOException ex) {
      throw new UncheckedIOException("The stored file could not be read", ex);
    }
  }

  // ---------------------------------------------------------------- checks

  /** What the bytes are, by their signature only (ADR-124: three signatures, no library). */
  static Kind sniff(byte[] b) {
    if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
      return Kind.JPEG;
    }
    if (b.length >= 8
        && (b[0] & 0xFF) == 0x89
        && b[1] == 'P'
        && b[2] == 'N'
        && b[3] == 'G'
        && b[4] == 0x0D
        && b[5] == 0x0A
        && b[6] == 0x1A
        && b[7] == 0x0A) {
      return Kind.PNG;
    }
    if (b.length >= 5 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F' && b[4] == '-') {
      return Kind.PDF;
    }
    throw new DomainException(
        ErrorCode.UNSUPPORTED_FILE_TYPE, "Only photos (JPEG or PNG) and PDF files can be uploaded");
  }

  /** The brands of an MP4 file; others in the same container, such as HEIC photos, are refused. */
  private static final Set<String> MP4_BRANDS =
      Set.of("isom", "iso2", "iso4", "iso5", "iso6", "mp41", "mp42", "avc1", "MSNV", "M4V ");

  /** A sound or a video by its signature, otherwise as for an upload. */
  static Kind sniffReceived(byte[] b) {
    String start = new String(b, 0, Math.min(b.length, 12), StandardCharsets.ISO_8859_1);
    if (start.startsWith("OggS")) {
      return Kind.OGG;
    }
    if (start.startsWith("#!AMR")) {
      return Kind.AMR;
    }
    if (start.startsWith("ID3")) {
      return Kind.MP3;
    }
    if (start.length() == 12 && start.startsWith("ftyp", 4)) {
      String brand = start.substring(8);
      if (brand.startsWith("M4A")) {
        return Kind.M4A;
      }
      if (brand.startsWith("3gp")) {
        return Kind.THREE_GP;
      }
      if (MP4_BRANDS.contains(brand)) {
        return Kind.MP4;
      }
    }
    // An MPEG sound frame starts with 11 set bits; layer 0 is AAC.
    if (b.length > 2 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xF0) == 0xF0) {
      return (b[1] & 0x06) == 0 ? Kind.AAC : Kind.MP3;
    }
    if (b.length > 2 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xF0) == 0xE0) {
      return Kind.MP3;
    }
    return sniff(b);
  }

  /**
   * Decodes and writes the image again, which keeps the pixels and drops every metadata block —
   * EXIF, GPS, comments (AGENTS.md §6.4).
   */
  private static byte[] reencode(byte[] content, Kind kind) {
    try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
      Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
      if (in == null || !readers.hasNext()) {
        throw unreadable();
      }
      ImageReader reader = readers.next();
      try {
        reader.setInput(in, true, true);
        long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
        if (pixels <= 0 || pixels > MAX_PIXELS) {
          throw new DomainException(
              ErrorCode.UNSUPPORTED_FILE_TYPE, "The image is too large to accept");
        }
        BufferedImage image = reader.read(0);
        if (kind == Kind.JPEG && image.getColorModel().hasAlpha()) {
          BufferedImage rgb =
              new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
          rgb.getGraphics().drawImage(image, 0, 0, null);
          image = rgb;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(content.length);
        if (!ImageIO.write(image, kind == Kind.PNG ? "png" : "jpg", out)) {
          throw unreadable();
        }
        return out.toByteArray();
      } finally {
        reader.dispose();
      }
    } catch (IOException | RuntimeException ex) {
      if (ex instanceof DomainException de) {
        throw de;
      }
      throw unreadable();
    }
  }

  private static DomainException unreadable() {
    return new DomainException(
        ErrorCode.UNSUPPORTED_FILE_TYPE,
        "The photo could not be read. Please take it again or send it as a PDF.");
  }

  // ---------------------------------------------------------------- helpers

  private static String newKey() {
    byte[] bytes = new byte[24];
    RANDOM.nextBytes(bytes);
    return HexFormat.of().formatHex(bytes);
  }

  /** Two levels of folders from the key itself, so no directory grows unbounded. */
  private Path pathOf(String key) {
    if (!key.matches("^[0-9a-f]{48}$")) {
      throw new IllegalStateException("Malformed storage key");
    }
    Path p = root.resolve(key.substring(0, 2)).resolve(key.substring(2, 4)).resolve(key);
    if (!p.normalize().startsWith(root)) {
      throw new IllegalStateException("Storage key escapes the root");
    }
    return p;
  }

  /** The name is kept for display and download only; it never reaches the file system. */
  static String safeName(String name, Kind kind) {
    String base = name == null ? "" : name.replaceAll("[\\\\/]", "_");
    base = base.replaceAll("[^A-Za-z0-9 ._()-]", "").strip();
    int dot = base.lastIndexOf('.');
    String stem = dot > 0 ? base.substring(0, dot) : base;
    if (stem.isBlank()) {
      stem = "document";
    }
    if (stem.length() > 120) {
      stem = stem.substring(0, 120);
    }
    return stem + "." + kind.extension();
  }

  private static String sha256(byte[] bytes) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException(ex);
    }
  }
}

package com.cargem.integration.internal.mailbox;

import java.time.Instant;
import java.util.List;

/**
 * A mailbox the lead reader can read (INT-R-43): the reader is written against this, not against
 * Microsoft Graph, so another provider is a new implementation and nothing else. Read-only by
 * contract: an implementation never marks, moves, flags or deletes a message (INT-R-38).
 */
public interface MailboxSource {

  /** One message as listed, before its content is fetched. */
  record Summary(String id, String internetMessageId, Instant receivedAt) {}

  /** The single mailbox this source reads; no other is ever addressed (INT-R-19). */
  String mailbox();

  /** Messages received at or after {@code since}, oldest first, at most {@code max}. */
  List<Summary> receivedSince(Instant since, int max);

  /** The original message (RFC 5322 / MIME), refused above {@code maxBytes}. */
  byte[] original(String id, int maxBytes);

  /** A failure staff can read: it never contains a credential or message content. */
  final class MailboxException extends RuntimeException {
    private final int status;

    public MailboxException(String message) {
      this(message, 0);
    }

    public MailboxException(String message, int status) {
      super(message);
      this.status = status;
    }

    public MailboxException(String message, Throwable cause) {
      super(message, cause);
      this.status = 0;
    }

    /** The HTTP status the mailbox answered with; 0 when it was something else. */
    public int status() {
      return status;
    }
  }

  /** This one message cannot be fetched (now); it says nothing about the others. */
  final class Unavailable extends RuntimeException {
    public Unavailable(String message) {
      super(message);
    }
  }

  /** The message is larger than the reader will store. */
  final class TooLarge extends RuntimeException {
    public TooLarge() {
      super("The message is too large to store");
    }
  }
}

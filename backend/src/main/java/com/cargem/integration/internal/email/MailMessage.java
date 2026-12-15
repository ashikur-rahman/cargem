package com.cargem.integration.internal.email;

import java.time.Instant;

/**
 * One received email, reduced to what the parsers need. {@code text} is the plain-text part, or the
 * HTML part converted to text when there is none. Nothing here is ever rendered as HTML or followed
 * as a link (INT-R-37).
 */
public record MailMessage(
    String messageId, String fromAddress, String subject, Instant sentAt, String text) {}

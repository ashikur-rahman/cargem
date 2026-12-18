package com.cargem.chat.internal.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The daily chat archive (FR-CHAT-010, ADR-127). Each night it records, per conversation, every
 * finished London day not yet archived: how many messages and the first and last. It copies counts
 * and ids only, and never moves, hides or deletes a message, so history reads exactly as before.
 * Runs dealership by dealership so every statement carries its tenant (ADR-045).
 */
@Component
public class ChatArchiveJob {

  private static final Logger log = LoggerFactory.getLogger(ChatArchiveJob.class);

  private final JdbcTemplate jdbc;
  private final Clock clock;

  public ChatArchiveJob(JdbcTemplate jdbc, Clock clock) {
    this.jdbc = jdbc;
    this.clock = clock;
  }

  @Scheduled(cron = "${cargem.chat.archive-cron:0 20 2 * * *}", zone = "Europe/London")
  public void scheduledRun() {
    int days = run(LocalDate.now(clock.withZone(ChatAccess.LONDON)));
    if (days > 0) {
      log.info("Chat archive: {} conversation days archived", days);
    }
  }

  /** Archives every day before {@code today}; returns how many conversation-days were added. */
  @Transactional
  public int run(LocalDate today) {
    List<Long> dealerships =
        jdbc.queryForList("SELECT id FROM dealerships ORDER BY id", Long.class);
    int total = 0;
    for (long d : dealerships) {
      total +=
          jdbc.update(
              """
              INSERT INTO chat_daily_archives
                (conversation_id, dealership_id, day, message_count, first_message_id, last_message_id)
              SELECT m.conversation_id, m.dealership_id, m.sent_day, count(*), min(m.id), max(m.id)
              FROM chat_messages m
              WHERE m.dealership_id = ? AND m.sent_day < ?
                AND NOT EXISTS (SELECT 1 FROM chat_daily_archives a
                                WHERE a.conversation_id = m.conversation_id AND a.day = m.sent_day)
              GROUP BY m.conversation_id, m.dealership_id, m.sent_day
              ON CONFLICT (conversation_id, day) DO NOTHING
              """,
              d,
              today);
    }
    return total;
  }
}

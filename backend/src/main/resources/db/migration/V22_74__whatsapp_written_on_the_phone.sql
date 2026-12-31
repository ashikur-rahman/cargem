-- V22_74: messages staff write in WhatsApp Business on the phone (decision 165, user 2026-12-31, 13:43). Data only.
--
-- Meta's calls with such messages were saved and passed over until this version, and so was what became of them.
-- Everything since the first of them is looked through again: a message already held is passed over, and no message
-- goes back a step, so nothing doubles. The minute before is for a status that came ahead of its message.
UPDATE whatsapp_webhook_events
   SET state = 'RECEIVED', attempts = 0, next_attempt_at = NULL, processed_at = NULL
 WHERE state = 'PROCESSED'
   AND received_at >= (SELECT min(received_at) - interval '1 minute'
                         FROM whatsapp_webhook_events
                        WHERE body LIKE '%"smb_message_echoes"%');

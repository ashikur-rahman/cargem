-- V22_43 (ADR-144, user 28 Dec 13:04): on the lead board Reserved / Deposit comes before
-- Booking / Viewing. Only where the shipped order is still in place; codes and history are unchanged.
UPDATE pipeline_stages b
   SET position = r.position, version = b.version + 1
  FROM pipeline_stages r
 WHERE b.board = 'LEAD' AND b.code = 'BOOKING_VIEWING'
   AND r.board = 'LEAD' AND r.code = 'RESERVED_DEPOSIT'
   AND r.dealership_id = b.dealership_id
   AND b.position = 3 AND r.position = 4;

UPDATE pipeline_stages r
   SET position = 3, version = r.version + 1
 WHERE r.board = 'LEAD' AND r.code = 'RESERVED_DEPOSIT' AND r.position = 4
   AND EXISTS (SELECT 1 FROM pipeline_stages b
                WHERE b.dealership_id = r.dealership_id AND b.board = 'LEAD'
                  AND b.code = 'BOOKING_VIEWING' AND b.position = 4);

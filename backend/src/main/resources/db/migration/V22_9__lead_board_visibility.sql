-- V22_9: a manager may hide a lead from the board and list, or show it again (EP-LBC-008).
-- Won leads now stay in the Won column until hidden. Additive: existing rows keep NULL (visible).

ALTER TABLE leads
    ADD COLUMN board_hidden_at TIMESTAMPTZ,
    ADD COLUMN board_hidden_by BIGINT;

ALTER TABLE leads
    ADD CONSTRAINT fk_leads_board_hidden_by
        FOREIGN KEY (board_hidden_by) REFERENCES users (id) ON DELETE SET NULL;

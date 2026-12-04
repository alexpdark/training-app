ALTER TYPE payment_status ADD VALUE 'REFUND_PENDING';

ALTER TABLE program_purchases
    ADD COLUMN revoked_at TIMESTAMPTZ;

CREATE INDEX idx_program_purchases_user_active
    ON program_purchases (user_id, program_id)
    WHERE revoked_at IS NULL;

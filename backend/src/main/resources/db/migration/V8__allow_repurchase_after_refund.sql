ALTER TABLE program_purchases
    DROP CONSTRAINT IF EXISTS program_purchases_user_id_program_id_key;

DROP INDEX IF EXISTS idx_program_purchases_user_active;

CREATE UNIQUE INDEX idx_program_purchases_user_active
    ON program_purchases (user_id, program_id)
    WHERE revoked_at IS NULL;

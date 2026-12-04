CREATE UNIQUE INDEX idx_one_pending_invoice_per_user_program
    ON payment_transactions (user_id, program_id)
    WHERE status = 'PENDING';

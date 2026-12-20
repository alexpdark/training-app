ALTER TABLE payment_transactions
    ADD COLUMN refund_confirmed_at TIMESTAMPTZ;

CREATE INDEX idx_payment_transactions_refund_reconcile
    ON payment_transactions (updated_at, id)
    WHERE status = 'REFUND_PENDING';
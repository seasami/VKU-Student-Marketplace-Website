-- Run the two preflight queries separately and review before ALTER.
SET @minutes = COALESCE(@payment_minutes, 30);
SELECT COUNT(*) AS immediately_expired FROM market_order
WHERE status='PENDING_PAYMENT' AND paid_at IS NULL
  AND accepted_at + INTERVAL @minutes MINUTE <= NOW();
SELECT order_id FROM market_order WHERE status='PENDING_PAYMENT' AND accepted_at IS NULL;

ALTER TABLE market_order ADD COLUMN payment_due_at DATETIME NULL AFTER accepted_at,
  ADD INDEX idx_order_due (status, payment_due_at, order_id);
UPDATE market_order SET payment_due_at = accepted_at + INTERVAL @minutes MINUTE
WHERE status='PENDING_PAYMENT' AND accepted_at IS NOT NULL AND paid_at IS NULL;

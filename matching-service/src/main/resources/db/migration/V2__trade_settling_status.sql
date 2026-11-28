-- Allow SETTLING status on trades to block concurrent cancellation during settlement (HIGH-01)
ALTER TABLE trades DROP CONSTRAINT IF EXISTS trade_status_check;
ALTER TABLE trades ADD CONSTRAINT trade_status_check
    CHECK (trade_status IN ('PENDING', 'MATCHED', 'TRANSFER', 'SETTLING', 'SETTLED', 'CANCELLED', 'FAILED'));

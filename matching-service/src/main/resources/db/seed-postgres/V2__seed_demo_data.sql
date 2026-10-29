-- =========================================================================
-- DEVELOPMENT DEMO DATA (PostgreSQL dialect) — see db/seed/V2 for details.
-- =========================================================================
INSERT INTO listings (seller_id, energy_amount, available_amount, price_per_unit, status, created_at) VALUES
 (1, 10.000, 10.000, 6.00, 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '30 minutes'),
 (1, 5.000,  5.000,  6.50, 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '20 minutes'),
 (2, 8.000,  8.000,  5.75, 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '10 minutes');

-- =========================================================================
-- DEVELOPMENT DEMO DATA — sample active listings so the marketplace UI has
-- something to show immediately. sellerId 1/2 match the seeded prosumers.
-- NOT real market data. Applied only in dev/docker profiles.
-- =========================================================================
INSERT INTO listings (seller_id, energy_amount, available_amount, price_per_unit, status, created_at) VALUES
 (1, 10.000, 10.000, 6.00, 'ACTIVE', DATEADD('MINUTE', -30, CURRENT_TIMESTAMP)),
 (1, 5.000,  5.000,  6.50, 'ACTIVE', DATEADD('MINUTE', -20, CURRENT_TIMESTAMP)),
 (2, 8.000,  8.000,  5.75, 'ACTIVE', DATEADD('MINUTE', -10, CURRENT_TIMESTAMP));

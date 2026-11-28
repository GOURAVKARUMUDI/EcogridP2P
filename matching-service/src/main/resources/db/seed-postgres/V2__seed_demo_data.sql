-- =========================================================================
-- DEVELOPMENT DEMO DATA — open sell listings from the seeded prosumers.
-- =========================================================================
INSERT INTO energy_listings (seller_id, energy_amount, remaining_energy, price_per_kwh, listing_status, created_at) VALUES
 ('22222222-2222-2222-2222-222222222222', 10.000, 10.000, 6.00, 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '30 minutes'),
 ('22222222-2222-2222-2222-222222222222',  5.000,  5.000, 6.50, 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '20 minutes'),
 ('55555555-5555-5555-5555-555555555555',  8.000,  8.000, 5.75, 'ACTIVE', CURRENT_TIMESTAMP - INTERVAL '10 minutes');

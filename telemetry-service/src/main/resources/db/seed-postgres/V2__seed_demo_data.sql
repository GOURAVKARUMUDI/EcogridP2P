-- =========================================================================
-- DEVELOPMENT DEMO DATA — simulated meter readings for the two seeded
-- prosumers (Anita Rao 2222..., Vikram Shetty 5555...). NOT real telemetry.
-- Applied only by the docker profile (and cloud, if you keep the seed folder).
-- =========================================================================
INSERT INTO telemetry (prosumer_id, energy_generated, energy_consumed, recorded_at) VALUES
 ('22222222-2222-2222-2222-222222222222', 2.100, 0.800, CURRENT_TIMESTAMP - INTERVAL '20 minutes'),
 ('22222222-2222-2222-2222-222222222222', 2.450, 0.900, CURRENT_TIMESTAMP - INTERVAL '15 minutes'),
 ('22222222-2222-2222-2222-222222222222', 2.800, 1.100, CURRENT_TIMESTAMP - INTERVAL '10 minutes'),
 ('22222222-2222-2222-2222-222222222222', 3.050, 1.000, CURRENT_TIMESTAMP - INTERVAL '5 minutes'),
 ('55555555-5555-5555-5555-555555555555', 1.600, 0.700, CURRENT_TIMESTAMP - INTERVAL '15 minutes'),
 ('55555555-5555-5555-5555-555555555555', 1.900, 0.750, CURRENT_TIMESTAMP - INTERVAL '5 minutes'),
 ('33333333-3333-3333-3333-333333333333', 0.000, 1.400, CURRENT_TIMESTAMP - INTERVAL '5 minutes');

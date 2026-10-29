-- =========================================================================
-- DEVELOPMENT DEMO DATA (PostgreSQL dialect) — simulated minute-level meter
-- readings for prosumerId 1 and 2. NOT real telemetry. Applied only when
-- the docker/postgres profile is active.
-- =========================================================================
INSERT INTO telemetry (prosumer_id, energy_generated, energy_consumed, recorded_at) VALUES
 (1, 2.100, 0.800, CURRENT_TIMESTAMP - INTERVAL '20 minutes'),
 (1, 2.450, 0.900, CURRENT_TIMESTAMP - INTERVAL '15 minutes'),
 (1, 3.020, 1.100, CURRENT_TIMESTAMP - INTERVAL '10 minutes'),
 (1, 3.420, 1.100, CURRENT_TIMESTAMP - INTERVAL '5 minutes'),
 (1, 3.600, 1.250, CURRENT_TIMESTAMP),
 (2, 1.800, 1.500, CURRENT_TIMESTAMP - INTERVAL '20 minutes'),
 (2, 1.950, 1.600, CURRENT_TIMESTAMP - INTERVAL '10 minutes'),
 (2, 2.100, 1.700, CURRENT_TIMESTAMP);

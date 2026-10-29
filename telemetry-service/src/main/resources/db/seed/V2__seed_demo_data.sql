-- =========================================================================
-- DEVELOPMENT DEMO DATA — simulated minute-level meter readings for
-- prosumerId 1 and 2 (matching the seeded prosumers in prosumer-service).
-- NOT real telemetry. Applied only in dev/docker profiles.
-- =========================================================================
INSERT INTO telemetry (prosumer_id, energy_generated, energy_consumed, recorded_at) VALUES
 (1, 2.100, 0.800, DATEADD('MINUTE', -20, CURRENT_TIMESTAMP)),
 (1, 2.450, 0.900, DATEADD('MINUTE', -15, CURRENT_TIMESTAMP)),
 (1, 3.020, 1.100, DATEADD('MINUTE', -10, CURRENT_TIMESTAMP)),
 (1, 3.420, 1.100, DATEADD('MINUTE', -5,  CURRENT_TIMESTAMP)),
 (1, 3.600, 1.250, CURRENT_TIMESTAMP),
 (2, 1.800, 1.500, DATEADD('MINUTE', -20, CURRENT_TIMESTAMP)),
 (2, 1.950, 1.600, DATEADD('MINUTE', -10, CURRENT_TIMESTAMP)),
 (2, 2.100, 1.700, CURRENT_TIMESTAMP);

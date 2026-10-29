-- =========================================================================
-- DEVELOPMENT DEMO DATA — NOT real users. Applied only in dev/docker
-- profiles (see application.yml: flyway.locations) so the UI has something
-- to demonstrate immediately. Never applied against a production profile.
-- Password for every seeded account is: "Password@123"
-- (BCrypt hash below is precomputed for that literal string.)
--
-- The four canonical demo accounts map 1:1 to the four platform roles so a
-- reviewer can log in as each and see a genuinely different dashboard.
-- Two extra PROSUMER accounts are seeded so the marketplace has more than
-- one seller to browse/compare in the Buyer and Operator views.
-- =========================================================================
INSERT INTO prosumers (name, email, password, grid_node_id, role, status) VALUES
 ('Platform Admin', 'admin@example.com',    '$2b$10$VkY6gkZj65HGqi2uIur/se7PkKvDSG1pZwkcF4qgh.CVDojV2HCDu', 'NODE-ADMIN-000', 'ADMIN',    'ACTIVE'),
 ('Anita Rao',       'prosumer@example.com', '$2b$10$VkY6gkZj65HGqi2uIur/se7PkKvDSG1pZwkcF4qgh.CVDojV2HCDu', 'NODE-NLR-014',   'PROSUMER', 'ACTIVE'),
 ('Meera Iyer',      'buyer@example.com',    '$2b$10$VkY6gkZj65HGqi2uIur/se7PkKvDSG1pZwkcF4qgh.CVDojV2HCDu', 'NODE-NLR-007',   'BUYER',    'ACTIVE'),
 ('Grid Operator',   'operator@example.com', '$2b$10$VkY6gkZj65HGqi2uIur/se7PkKvDSG1pZwkcF4qgh.CVDojV2HCDu', 'NODE-OPS-001',   'OPERATOR', 'ACTIVE'),
 ('Vikram Shetty',   'vikram@ecogrid.dev',   '$2b$10$VkY6gkZj65HGqi2uIur/se7PkKvDSG1pZwkcF4qgh.CVDojV2HCDu', 'NODE-NLR-022',   'PROSUMER', 'ACTIVE'),
 ('Rahul Nair',      'rahul@ecogrid.dev',    '$2b$10$VkY6gkZj65HGqi2uIur/se7PkKvDSG1pZwkcF4qgh.CVDojV2HCDu', 'NODE-NLR-031',   'PROSUMER', 'ACTIVE');

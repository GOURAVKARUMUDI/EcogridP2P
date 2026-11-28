package com.ecogrid.prosumer.service;

import com.ecogrid.prosumer.dto.ProsumerResponse;
import com.ecogrid.prosumer.dto.RegisterRequest;
import com.ecogrid.prosumer.entity.Role;
import com.ecogrid.prosumer.exception.DuplicateEmailException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Repeatable real-PostgreSQL regression test verifying:
 * 1. Effective DataSource identity (database, schema, user, server port) without exposing secrets.
 * 2. Real committed persistence of user registration in PostgreSQL (no test-level rollback).
 * 3. Duplicate email constraint throws DuplicateEmailException without creating phantom rows.
 */
@SpringBootTest
@TestPropertySource(properties = {
        "eureka.client.enabled=false"
})
class ProsumerDatabaseIdentityAndPersistenceTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AuthService authService;

    @Autowired
    private ProsumerService prosumerService;

    @Test
    @DisplayName("DataSource connects to intended ecogrid_p2p / public schema and commits real registrations")
    void dataSourceIdentity_andRealCommittedPersistence() {
        Map<String, Object> identity = jdbcTemplate.queryForMap("""
                SELECT
                    current_database() AS db,
                    current_schema() AS schema_name,
                    current_user AS db_user,
                    inet_server_port() AS server_port,
                    pg_backend_pid() AS backend_pid
                """);

        assertThat(identity.get("db")).isEqualTo("ecogrid_p2p");
        assertThat(identity.get("schema_name")).isEqualTo("public");
        assertThat(((Number) identity.get("server_port")).intValue()).isIn(5432, 5433);

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email = "ecogrid_persistence_it_" + suffix + "@example.com";
        RegisterRequest req = new RegisterRequest();
        req.setName("ECOGRID_PERSISTENCE_IT_" + suffix);
        req.setEmail(email);
        req.setPassword("TestUser@123!");
        req.setGridNodeId("NODE-IT-" + suffix);
        req.setAccountType(Role.PROSUMER);

        ProsumerResponse created = authService.register(req);
        try {
            // Independently verify committed row via JdbcTemplate
            Map<String, Object> persisted = jdbcTemplate.queryForMap(
                    "SELECT prosumer_id, email, name, role, status FROM prosumers WHERE email = ?", email);
            assertThat(persisted.get("prosumer_id")).isEqualTo(created.getProsumerId());
            assertThat(persisted.get("role")).isEqualTo("PROSUMER");
            assertThat(persisted.get("status")).isEqualTo("ACTIVE");

            // Duplicate email must fail with DuplicateEmailException (409) and keep row count = 1
            assertThatThrownBy(() -> authService.register(req))
                    .isInstanceOf(DuplicateEmailException.class);
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM prosumers WHERE email = ?", Integer.class, email);
            assertThat(count).isEqualTo(1);
        } finally {
            prosumerService.delete(created.getProsumerId(), "test-cleanup@example.com", null, "ADMIN");
        }
    }
}

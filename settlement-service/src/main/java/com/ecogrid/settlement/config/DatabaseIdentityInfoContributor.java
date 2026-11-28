package com.ecogrid.settlement.config;

import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Exposes non-sensitive database connectivity diagnostics on {@code /actuator/info}.
 * Deliberately omits database user, host/IP, port, and backend PID to avoid
 * leaking internal infrastructure details on public info endpoints.
 */
@Component
public class DatabaseIdentityInfoContributor implements InfoContributor {

    private final JdbcTemplate jdbcTemplate;

    public DatabaseIdentityInfoContributor(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void contribute(Info.Builder builder) {
        try {
            Map<String, Object> row = jdbcTemplate.queryForMap(
                    "SELECT current_database() AS database, current_schema() AS schema");
            Map<String, Object> safe = new LinkedHashMap<>();
            safe.put("status", "CONNECTED");
            safe.put("database", row.get("database"));
            safe.put("schema", row.get("schema"));
            builder.withDetail("databaseIdentity", safe);
        } catch (Exception ex) {
            builder.withDetail("databaseIdentity", Map.of("status", "UNAVAILABLE"));
        }
    }
}

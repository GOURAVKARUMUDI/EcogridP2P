package com.ecogrid.prosumer.config;

import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Exposes safe, secret-free runtime PostgreSQL identity on /actuator/info
 * by querying this service's actual configured DataSource / JdbcTemplate.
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
            Map<String, Object> row = jdbcTemplate.queryForMap("""
                    SELECT
                        current_database() AS database,
                        current_schema() AS schema,
                        current_user AS db_user,
                        COALESCE(inet_server_addr()::text, 'local') AS server_addr,
                        inet_server_port() AS server_port,
                        pg_backend_pid() AS backend_pid
                    """);
            Map<String, Object> safe = new LinkedHashMap<>();
            safe.put("database", row.get("database"));
            safe.put("schema", row.get("schema"));
            safe.put("user", row.get("db_user"));
            safe.put("serverAddr", row.get("server_addr"));
            safe.put("serverPort", row.get("server_port"));
            safe.put("backendPid", row.get("backend_pid"));
            builder.withDetail("databaseIdentity", safe);
        } catch (Exception ex) {
            builder.withDetail("databaseIdentity", Map.of("error", ex.getClass().getSimpleName()));
        }
    }
}

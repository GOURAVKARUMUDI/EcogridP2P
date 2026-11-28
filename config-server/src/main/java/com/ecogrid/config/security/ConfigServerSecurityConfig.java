package com.ecogrid.config.security;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Set;

/**
 * Protects all Spring Cloud Config Server endpoints with HTTP Basic authentication
 * while keeping {@code /actuator/health} and {@code /actuator/info} open for
 * readiness probes. Prevents accidental public exposure of configuration endpoints
 * and fails fast if deployment profiles retain the local development password.
 */
@Configuration
@EnableWebSecurity
public class ConfigServerSecurityConfig {

    static final String DEV_DEFAULT_PASSWORD = "dev-config-secret-change-me";
    private static final Set<String> STRICT_PROFILES = Set.of("cloud", "prod", "production");

    private final Environment environment;
    private final String username;
    private final String password;

    public ConfigServerSecurityConfig(
            Environment environment,
            @Value("${ecogrid.config.security.username:config-client}") String username,
            @Value("${ecogrid.config.security.password:dev-config-secret-change-me}") String password) {
        this.environment = environment;
        this.username = username;
        this.password = password;
    }

    @PostConstruct
    void validateCredentialsForDeployment() {
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            throw new IllegalStateException("Config Server credentials must not be blank");
        }
        boolean strictProfile = Arrays.stream(environment.getActiveProfiles())
                .map(String::toLowerCase)
                .anyMatch(STRICT_PROFILES::contains);
        if (strictProfile && (DEV_DEFAULT_PASSWORD.equals(password) || password.length() < 16)) {
            throw new IllegalStateException(
                    "Refusing to start Config Server in deployment profile with default or weak CONFIG_SERVER_PASSWORD");
        }
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(PasswordEncoder encoder) {
        var client = User.builder()
                .username(username)
                .password(encoder.encode(password))
                .roles("CONFIG_CLIENT")
                .build();
        return new InMemoryUserDetailsManager(client);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/encrypt", "/decrypt").denyAll()
                        .anyRequest().authenticated())
                .httpBasic(Customizer.withDefaults());
        return http.build();
    }
}

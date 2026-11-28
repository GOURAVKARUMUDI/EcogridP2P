package com.ecogrid.config.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConfigServerSecurityConfigTest {

    @Test
    @DisplayName("Allows default dev password in local native profile")
    void allowsDefaultPassword_inDevProfile() {
        MockEnvironment env = new MockEnvironment().withProperty("dummy", "1");
        env.setActiveProfiles("native");
        var cfg = new ConfigServerSecurityConfig(env, "config-client", ConfigServerSecurityConfig.DEV_DEFAULT_PASSWORD);
        assertThatCode(cfg::validateCredentialsForDeployment).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Rejects default dev password in cloud/prod profile")
    void rejectsDefaultPassword_inCloudProfile() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("native", "cloud");
        var cfg = new ConfigServerSecurityConfig(env, "config-client", ConfigServerSecurityConfig.DEV_DEFAULT_PASSWORD);
        assertThatThrownBy(cfg::validateCredentialsForDeployment)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CONFIG_SERVER_PASSWORD");
    }

    @Test
    @DisplayName("Accepts strong custom password in cloud profile")
    void acceptsStrongPassword_inCloudProfile() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("native", "cloud");
        var cfg = new ConfigServerSecurityConfig(env, "config-client", "Sup3rStr0ngPr0dConfigSecret2026!");
        assertThatCode(cfg::validateCredentialsForDeployment).doesNotThrowAnyException();
    }
}

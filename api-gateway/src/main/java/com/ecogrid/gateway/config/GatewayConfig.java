package com.ecogrid.gateway.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({JwtProperties.class, RateLimitProperties.class})
public class GatewayConfig {

    @Bean
    public JwtValidator jwtValidator(JwtProperties jwtProperties) {
        return new JwtValidator(jwtProperties.getSecret());
    }
}

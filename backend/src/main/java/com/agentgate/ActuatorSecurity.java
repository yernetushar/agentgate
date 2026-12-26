package com.agentgate;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class ActuatorSecurity {
    // Open only for local monitoring; the port is bound to 127.0.0.1 and nginx does not proxy it
    @Bean
    @Order(1)
    SecurityFilterChain actuatorChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/actuator/health", "/actuator/prometheus")
            .authorizeHttpRequests(a -> a.anyRequest().permitAll());
        return http.build();
    }
}

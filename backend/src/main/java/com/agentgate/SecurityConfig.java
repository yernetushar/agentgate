package com.agentgate;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Configuration
class SecurityConfig {

    @Bean
    SecurityFilterChain chain(HttpSecurity http) throws Exception {
        // CSRF is off because the UI sends the Authorization header itself; no cookies are used
        http.csrf(c -> c.disable())
            .authorizeHttpRequests(a -> a
                .requestMatchers("/claims/*/approve", "/claims/*/reject").hasRole("MANAGER")
                .anyRequest().authenticated())
            .httpBasic(b -> b.authenticationEntryPoint(
                (req, res, e) -> res.sendError(HttpServletResponse.SC_UNAUTHORIZED)));
        return http.build();
    }

    // No default passwords: the app will not start without them
    @Bean
    UserDetailsService users(@Value("${CLERK_PASSWORD}") String clerk,
                             @Value("${MANAGER_PASSWORD}") String manager) {
        PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        return new InMemoryUserDetailsManager(
            User.withUsername("clerk").password(encoder.encode(clerk)).roles("USER").build(),
            User.withUsername("manager").password(encoder.encode(manager)).roles("MANAGER").build());
    }
}

@RestController
class MeController {
    @GetMapping("/me")
    String me(Authentication auth) {
        return auth.getName().equals("manager") ? "MANAGER" : "USER";
    }
}

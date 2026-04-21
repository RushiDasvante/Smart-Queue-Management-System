package com.queuemanagement.config;

import com.queuemanagement.security.JwtAuthFilter;
import com.queuemanagement.security.UserDetailsServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.queuemanagement.util.ApiResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.AuthenticationEntryPoint;
import java.io.IOException;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity          // enables @PreAuthorize at method level
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter          jwtAuthFilter;
    private final UserDetailsServiceImpl userDetailsService;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
            // REST APIs don't use CSRF tokens
            .csrf(AbstractHttpConfigurer::disable)

            // No session — every request is authenticated via JWT
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            .authorizeHttpRequests(auth -> auth
                // Public endpoints
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/api/health").permitAll()
                // SSE — customers only
                .requestMatchers(HttpMethod.GET, "/api/queues/*/live")
                    .hasRole("CUSTOMER")

                // Open queue listing — customers only
                .requestMatchers(HttpMethod.GET, "/api/queues/open")
                    .hasRole("CUSTOMER")

                // Provider-only queue management
                .requestMatchers(HttpMethod.POST,   "/api/queues")
                    .hasRole("PROVIDER")
                .requestMatchers(HttpMethod.GET,    "/api/queues/my")
                    .hasRole("PROVIDER")
                .requestMatchers(HttpMethod.PUT,    "/api/queues/*/status")
                    .hasRole("PROVIDER")
                .requestMatchers(HttpMethod.GET,    "/api/queues/*/tokens")
                    .hasRole("PROVIDER")
                .requestMatchers(HttpMethod.GET,    "/api/queues/*/stats")
                    .hasRole("PROVIDER")

                // Token status updates — provider only
                .requestMatchers(HttpMethod.PUT,    "/api/tokens/*/status")
                    .hasRole("PROVIDER")

                // Customer token operations
                .requestMatchers(HttpMethod.POST,   "/api/queues/*/join")
                    .hasRole("CUSTOMER")
                .requestMatchers(HttpMethod.GET,    "/api/tokens/*/position")
                    .hasRole("CUSTOMER")
                .requestMatchers(HttpMethod.DELETE, "/api/tokens/*/leave")
                    .hasRole("CUSTOMER")

                // Everything else requires authentication
                .anyRequest().authenticated()
            )
            .exceptionHandling(ex -> ex
            	    .authenticationEntryPoint(unauthorizedHandler())
            	)

            // Wire in our JWT filter before Spring's username/password filter
            .authenticationProvider(authenticationProvider())
            .addFilterBefore(jwtAuthFilter,
                    UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
    @Bean
    public AuthenticationEntryPoint unauthorizedHandler() {
        return (request, response, authException) -> {
            response.setContentType("application/json");
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            new ObjectMapper().writeValue(
                response.getOutputStream(),
                ApiResponse.failure("Authentication required. Please provide a valid JWT token.")
            );
        };
    }
    
}
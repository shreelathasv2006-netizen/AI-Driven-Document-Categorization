package com.college.doccategorization.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security configuration — Member 4 open-access stub.
 *
 * <h3>Current behaviour</h3>
 * <p>All HTTP requests are permitted without authentication. CSRF protection
 * is disabled. No session is created. This allows Member 4 features to be
 * developed and tested without a working authentication layer.</p>
 *
 * <h3>What Member 3 (Authentication) must replace</h3>
 * <p>Member 3 should delete this class and provide a replacement
 * {@code SecurityFilterChain} bean that enforces the following rules:</p>
 * <ul>
 *   <li>JWT or session-based authentication on all protected routes.</li>
 *   <li>Google OAuth2 login flow (client registration is already configured
 *       in {@code application.properties} via {@code GOOGLE_CLIENT_ID} /
 *       {@code GOOGLE_CLIENT_SECRET}).</li>
 *   <li>Username/password authentication against the {@code users} table
 *       (Member 3 creates this table).</li>
 * </ul>
 *
 * <h3>Member 4 endpoints that require authentication decisions</h3>
 * <p>The following Spring Boot endpoints are currently open and must be
 * protected once auth is in place. The recommended access level is noted
 * for each, but Member 3 makes the final call.</p>
 * <table border="1">
 *   <tr><th>Method</th><th>Path</th><th>Suggested access</th></tr>
 *   <tr><td>GET</td>  <td>/api/v1/documents/search</td>              <td>Authenticated users</td></tr>
 *   <tr><td>GET</td>  <td>/api/v1/documents/{uuid}</td>              <td>Authenticated users</td></tr>
 *   <tr><td>GET</td>  <td>/api/v1/documents/{uuid}/view</td>         <td>Authenticated users</td></tr>
 *   <tr><td>GET</td>  <td>/api/v1/documents/{uuid}/download</td>     <td>Authenticated users</td></tr>
 *   <tr><td>POST</td> <td>/api/v1/documents/{uuid}/extract</td>      <td>Admin or service role</td></tr>
 * </table>
 *
 * <h3>Python FastAPI AI service (separate process — port 8000)</h3>
 * <p>The FastAPI service has no authentication at this stage. It is called
 * exclusively by the Spring Boot backend over the internal network. Member 3
 * should ensure the FastAPI service is not reachable from the public internet,
 * or add an API key/shared-secret mechanism to its endpoints:</p>
 * <ul>
 *   <li>{@code POST /api/v1/ocr/extract}</li>
 *   <li>{@code GET  /api/v1/ocr/health}</li>
 * </ul>
 *
 * <h3>CORS</h3>
 * <p>Controllers currently use {@code @CrossOrigin(origins = "*")}. Member 3
 * should replace this with an explicit allowed-origins list (e.g. the
 * production frontend domain) registered in a {@code CorsConfigurationSource}
 * bean, referenced from the {@code SecurityFilterChain}.</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            // CSRF not required for a stateless REST API.
            // Member 3: re-evaluate if cookie-based session auth is introduced.
            .csrf(AbstractHttpConfigurer::disable)

            // Stateless — no HTTP sessions created or used.
            // Member 3: change to IF_REQUIRED if session-based auth is chosen.
            .sessionManagement(session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // ---------------------------------------------------------------
            // TODO (Member 3): Replace the line below with route-specific
            // rules, for example:
            //
            //   .authorizeHttpRequests(auth -> auth
            //       .requestMatchers("/api/v1/auth/**").permitAll()
            //       .requestMatchers(HttpMethod.POST, "/api/v1/documents/*/extract")
            //           .hasRole("ADMIN")
            //       .anyRequest().authenticated()
            //   )
            //   .oauth2Login(...)
            //   .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            // ---------------------------------------------------------------
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());

        return http.build();
    }
}

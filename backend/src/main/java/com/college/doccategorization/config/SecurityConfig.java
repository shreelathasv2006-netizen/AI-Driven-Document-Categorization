package com.college.doccategorization.config;

import com.college.doccategorization.security.CustomOAuth2UserService;
import com.college.doccategorization.security.CustomOidcUserService;
import com.college.doccategorization.security.CustomUserDetailsService;
import com.college.doccategorization.security.OAuth2LoginFailureHandler;
import com.college.doccategorization.security.OAuth2LoginSuccessHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Spring Security configuration.
 *
 * <h3>Authentication mechanisms</h3>
 * <ul>
 *   <li><b>Password login</b>  –  {@code POST /api/auth/login} with email/username
 *       and BCrypt-hashed password.  Handled by {@link CustomUserDetailsService} +
 *       {@link DaoAuthenticationProvider}.</li>
 *   <li><b>Google OAuth2/OIDC</b>  –  Spring Security OAuth2 Client with the
 *       {@code openid} scope.  Routed through {@link CustomOidcUserService} (which
 *       extends {@link org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService})
 *       and wired via {@code oidcUserService()}.
 *       <br>
 *       <strong>Important:</strong> because the {@code openid} scope is requested,
 *       Spring Security uses the OIDC authentication path
 *       ({@code OidcAuthorizationCodeAuthenticationProvider}), not the plain OAuth2
 *       path.  Therefore the custom service <em>must</em> be wired with
 *       {@code .userInfoEndpoint(e -> e.oidcUserService(...))} — wiring it via
 *       {@code .userService()} only affects the non-OIDC path.</li>
 * </ul>
 *
 * <h3>Session handling</h3>
 * Both mechanisms share the same {@link HttpSessionSecurityContextRepository} so a
 * single JSESSIONID cookie works regardless of how the user signed in.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final CustomUserDetailsService  userDetailsService;
    private final CustomOidcUserService     customOidcUserService;
    private final CustomOAuth2UserService   customOAuth2UserService;
    private final OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler;
    private final OAuth2LoginFailureHandler oAuth2LoginFailureHandler;

    @Value("${spring.security.oauth2.client.registration.google.client-id:disabled}")
    private String googleClientId;

    public SecurityConfig(CustomUserDetailsService  userDetailsService,
                          CustomOidcUserService     customOidcUserService,
                          CustomOAuth2UserService   customOAuth2UserService,
                          OAuth2LoginSuccessHandler oAuth2LoginSuccessHandler,
                          OAuth2LoginFailureHandler oAuth2LoginFailureHandler) {
        this.userDetailsService          = userDetailsService;
        this.customOidcUserService       = customOidcUserService;
        this.customOAuth2UserService     = customOAuth2UserService;
        this.oAuth2LoginSuccessHandler   = oAuth2LoginSuccessHandler;
        this.oAuth2LoginFailureHandler   = oAuth2LoginFailureHandler;
    }

    // -------------------------------------------------------------------------
    // BCrypt password encoder
    // -------------------------------------------------------------------------

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // -------------------------------------------------------------------------
    // DAO authentication provider (email/username + BCrypt)
    // -------------------------------------------------------------------------

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    // -------------------------------------------------------------------------
    // AuthenticationManager – used by AuthService.login()
    // -------------------------------------------------------------------------

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    // -------------------------------------------------------------------------
    // SecurityContextRepository – persists the SecurityContext in the HTTP session.
    // Shared by both password-login (AuthService saves it explicitly) and
    // Google OIDC (SecurityContextPersistenceFilter saves it automatically).
    // -------------------------------------------------------------------------

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    // -------------------------------------------------------------------------
    // CORS
    // -------------------------------------------------------------------------

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(
                "http://localhost:3000",
                "http://localhost:5500",
                "http://127.0.0.1:5500",
                "http://localhost:8080",
                "http://127.0.0.1:8080"
        ));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);  // needed for JSESSIONID cookie

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    // -------------------------------------------------------------------------
    // Helper
    // -------------------------------------------------------------------------

    private boolean isGoogleOAuthConfigured() {
        return googleClientId != null
                && !googleClientId.isBlank()
                && !googleClientId.equals("disabled")
                && !googleClientId.startsWith("PASTE_");
    }

    // -------------------------------------------------------------------------
    // Security filter chain
    // -------------------------------------------------------------------------

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // CORS
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))

            // CSRF disabled – frontend uses JSON REST APIs only; no HTML form posts
            .csrf(AbstractHttpConfigurer::disable)

            // Wire the session-backed SecurityContextRepository.
            // requireExplicitSave=false → SecurityContextPersistenceFilter (which is
            // in the chain alongside the OAuth2 filters) saves the context automatically
            // at the end of every request, including after OAuth2LoginAuthenticationFilter
            // stores the authenticated principal.  This is the correct mode for a setup
            // that mixes a form-less REST login (password) with OAuth2 redirect flow.
            .securityContext(sc -> sc
                .securityContextRepository(securityContextRepository())
                .requireExplicitSave(false)
            )

            // Authorization rules
            .authorizeHttpRequests(auth -> auth
                // Static frontend pages
                .requestMatchers(
                    "/", "/index.html", "/login.html",
                    "/register.html", "/dashboard.html"
                ).permitAll()
                .requestMatchers("/assets/**", "/css/**", "/js/**", "/images/**").permitAll()
                // Public REST endpoints
                .requestMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                // OAuth2 internal endpoints (authorization redirect + callback)
                .requestMatchers("/oauth2/**", "/login/oauth2/**").permitAll()
                // CORS pre-flight
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                // Everything else requires authentication
                .anyRequest().authenticated()
            )

            // Password-based authentication provider
            .authenticationProvider(authenticationProvider())

            // Google OAuth2 / OIDC login
            .oauth2Login(oauth2 -> oauth2
                .userInfoEndpoint(endpoint -> endpoint
                    // oidcUserService() is called when the openid scope is present.
                    // userService() is called for plain OAuth2 (no openid scope).
                    // We wire both so the custom DB logic runs in either scenario.
                    .oidcUserService(customOidcUserService)
                    .userService(customOAuth2UserService)
                )
                .successHandler(oAuth2LoginSuccessHandler)
                .failureHandler(oAuth2LoginFailureHandler)
            )

            // Session management – prevent session fixation attacks
            .sessionManagement(session -> session
                .sessionFixation().migrateSession()
            )

            // Return JSON 401 for unauthenticated REST requests
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(401);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write(
                        "{\"success\":false," +
                        "\"message\":\"Authentication required. Please log in.\"}"
                    );
                })
            );

        return http.build();
    }
}

package com.college.doccategorization.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Handles the browser redirect after a successful Google OAuth2/OIDC login.
 *
 * <h3>How the session is persisted</h3>
 * Spring Security's {@code OAuth2LoginAuthenticationFilter} stores the
 * authenticated {@code OAuth2AuthenticationToken} in the
 * {@code SecurityContextHolder}.  The {@code SecurityContextPersistenceFilter}
 * (which wraps the entire filter chain) then writes the
 * {@code SecurityContext} into the HTTP session automatically at the end of
 * the request, because we configured
 * {@code .securityContext(sc -> sc.requireExplicitSave(false))} in
 * {@link com.college.doccategorization.config.SecurityConfig}.
 *
 * <p>This handler therefore only needs to redirect the browser.
 * It must <em>not</em> call a separate {@code saveContext()} because doing so
 * with a different {@code HttpSessionSecurityContextRepository} instance would
 * create a conflicting session attribute, potentially causing the next request
 * to load an empty context.
 */
@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final Logger log = LoggerFactory.getLogger(OAuth2LoginSuccessHandler.class);

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException {

        // Log success without exposing any credential or token information
        HttpSession session = request.getSession(false);
        log.info("OAuth2 login successful. Session created: {}. Principal type: {}",
                 session != null,
                 authentication.getPrincipal().getClass().getSimpleName());

        // The SecurityContextPersistenceFilter (requireExplicitSave=false) automatically
        // persists the SecurityContext into the HTTP session before this redirect reaches
        // the browser, so the JSESSIONID cookie is fully authenticated on arrival.
        response.sendRedirect("/dashboard.html");
    }
}

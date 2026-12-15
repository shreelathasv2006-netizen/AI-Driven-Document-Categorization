package com.college.doccategorization.security;

import com.college.doccategorization.entity.User;
import com.college.doccategorization.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Optional;

/**
 * Custom OIDC user service invoked by Spring Security when Google OAuth2 is used
 * with the {@code openid} scope.
 *
 * <p>When {@code openid} is included in the scopes, Spring Security uses the OIDC
 * authentication path ({@link OidcUserService}), not the plain OAuth2 path.
 * This class extends {@link OidcUserService} and is wired via
 * {@code oauth2Login().userInfoEndpoint().oidcUserService(...)} in
 * {@link com.college.doccategorization.config.SecurityConfig}.
 *
 * <h3>Account-linking policy</h3>
 * <ul>
 *   <li><b>New Google user</b> – a new MySQL {@link User} row is created with
 *       {@code auth_provider = GOOGLE} and the Google subject ID in
 *       {@code provider_id}.</li>
 *   <li><b>Existing LOCAL account with the same email</b> – the account is linked
 *       to Google: {@code auth_provider} is updated to {@code GOOGLE} and
 *       {@code provider_id} is saved.  The existing BCrypt password is intentionally
 *       preserved so the user can still log in with their password if they choose.</li>
 *   <li><b>Existing GOOGLE account</b> – authenticated directly; no DB change needed.</li>
 * </ul>
 *
 * <p>The returned {@link DefaultOidcUser} uses {@code "email"} as its
 * {@code nameAttributeKey}, so {@code authentication.getName()} always returns
 * the email – consistent with the principal name used by password-based login.
 */
@Service
public class CustomOidcUserService extends OidcUserService {

    private static final Logger log = LoggerFactory.getLogger(CustomOidcUserService.class);

    private final UserRepository userRepository;

    public CustomOidcUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Load, persist (or update) the local user account for the Google-authenticated
     * user, then return a principal whose {@code getName()} is the email address.
     */
    @Override
    @Transactional
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {

        // 1. Delegate to Spring Security to fetch and validate the OIDC ID token
        //    and call the userinfo endpoint.  This makes the outbound HTTP call to
        //    Google; we must not hold a DB lock during it, but @Transactional here
        //    is acceptable because the entire method is short-lived.
        OidcUser oidcUser = super.loadUser(userRequest);

        // 2. Extract identity claims
        OidcUserInfo userInfo  = oidcUser.getUserInfo();
        String email           = oidcUser.getEmail();
        String fullName        = oidcUser.getFullName();
        String googleSubjectId = oidcUser.getSubject(); // Google's stable, unique user ID

        // Validate that Google returned an email
        if (email == null || email.isBlank()) {
            log.error("Google OIDC login: email claim is missing (subject present={})",
                      googleSubjectId != null);
            throw new OAuth2AuthenticationException(
                new OAuth2Error("missing_email"),
                "Google did not return an email address. " +
                "Ensure the 'email' scope is enabled and the Google account has a verified email."
            );
        }

        // Log domain only – never log the full email or token values
        log.debug("Google OIDC login: processing request for domain={}",
                  email.contains("@") ? email.split("@")[1] : "unknown");

        // 3. Find or create the MySQL user record
        User user = processGoogleUser(email, fullName, googleSubjectId);

        // 4. Build a principal whose nameAttributeKey is "email" so that
        //    SecurityContextHolder.getContext().getAuthentication().getName()
        //    returns the email – the same value CustomUserDetailsService uses
        //    for password-based login.  This keeps /api/auth/me working uniformly.
        return new DefaultOidcUser(
            Collections.singleton(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())),
            oidcUser.getIdToken(),
            userInfo,
            "email"   // nameAttributeKey
        );
    }

    /**
     * Find the existing user record or create a new one, ensuring that
     * {@code auth_provider} and {@code provider_id} are always correctly persisted.
     *
     * <p>This method is extracted from {@link #loadUser} to make the three cases
     * explicit and easy to test independently:
     * <ol>
     *   <li>No account with this email → create new GOOGLE account.</li>
     *   <li>Existing LOCAL account → link it to Google (update provider fields).</li>
     *   <li>Existing GOOGLE account → verify provider ID is up to date, return as-is.</li>
     * </ol>
     */
    private User processGoogleUser(String email, String fullName, String googleSubjectId) {

        Optional<User> existing = userRepository.findByEmail(email);

        if (existing.isEmpty()) {
            // ----------------------------------------------------------------
            // Case 1: First-time Google login – create a brand-new account
            // ----------------------------------------------------------------
            log.info("Google OIDC login: no existing account for domain={} – creating new GOOGLE account",
                     email.split("@")[1]);

            User newUser = new User();
            newUser.setEmail(email);
            newUser.setFullName(fullName != null && !fullName.isBlank() ? fullName : email);
            newUser.setUsername(deriveUniqueUsername(email));
            newUser.setAuthProvider(User.AuthProvider.GOOGLE);  // ← explicitly GOOGLE
            newUser.setProviderId(googleSubjectId);
            // No password: Google-only accounts authenticate via OIDC, not BCrypt
            return userRepository.save(newUser);
        }

        User user = existing.get();

        if (user.getAuthProvider() == User.AuthProvider.LOCAL) {
            // ----------------------------------------------------------------
            // Case 2: Existing LOCAL account with the same email.
            //         Link the account to Google.
            //
            //         Policy: update auth_provider to GOOGLE and store the
            //         Google subject ID.  The existing BCrypt password is kept
            //         so the user can still log in with their password.
            //
            //         BUG THAT WAS HERE BEFORE: the previous code only set
            //         providerId but never updated auth_provider, leaving it
            //         as LOCAL in the database even after Google login.
            // ----------------------------------------------------------------
            log.info("Google OIDC login: found existing LOCAL account for domain={} – linking to Google",
                     email.split("@")[1]);

            user.setAuthProvider(User.AuthProvider.GOOGLE); // ← THE MISSING LINE
            user.setProviderId(googleSubjectId);
            return userRepository.save(user);
        }

        // --------------------------------------------------------------------
        // Case 3: Account already marked GOOGLE.
        //         Refresh the provider ID in case the Google subject changed
        //         (extremely rare, but defensive).
        // --------------------------------------------------------------------
        if (googleSubjectId != null
                && !googleSubjectId.equals(user.getProviderId())) {
            log.info("Google OIDC login: updating provider_id for existing GOOGLE account (domain={})",
                     email.split("@")[1]);
            user.setProviderId(googleSubjectId);
            return userRepository.save(user);
        }

        // No changes needed – return the managed entity as-is
        return user;
    }

    /**
     * Derives a username from the email local-part, replacing non-alphanumeric
     * characters with underscores, then appending a numeric suffix until unique.
     */
    private String deriveUniqueUsername(String email) {
        String base = email.split("@")[0]
                          .replaceAll("[^a-zA-Z0-9_]", "_")
                          .toLowerCase();
        if (base.length() < 3) base = base + "user";

        String candidate = base;
        int counter = 1;
        while (userRepository.existsByUsername(candidate)) {
            candidate = base + counter++;
        }
        return candidate;
    }
}

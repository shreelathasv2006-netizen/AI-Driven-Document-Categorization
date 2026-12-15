package com.college.doccategorization.security;

import com.college.doccategorization.entity.User;
import com.college.doccategorization.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Custom OAuth2 user service that:
 * <ol>
 *   <li>Fetches the Google user profile using the default Spring mechanism.</li>
 *   <li>Looks the user up in MySQL by email.</li>
 *   <li>Creates a new account if none exists, or updates the provider ID if the
 *       user previously registered with a password.</li>
 *   <li>Returns a {@link DefaultOAuth2User} whose {@code getName()} returns the
 *       user's <strong>email address</strong> — matching what
 *       {@link CustomUserDetailsService} uses as the principal name for
 *       password-based login.  This consistency means {@code /api/auth/me} works
 *       identically regardless of how the user signed in.</li>
 * </ol>
 */
@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    private static final Logger log = LoggerFactory.getLogger(CustomOAuth2UserService.class);

    private final UserRepository userRepository;

    public CustomOAuth2UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Load the OAuth2 user, persist / update the local account, and return a
     * principal whose name attribute key is "email".
     */
    @Override
    @Transactional
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {

        // 1. Fetch the raw profile from Google
        OAuth2User oauthUser = super.loadUser(userRequest);

        String email      = oauthUser.getAttribute("email");
        String name       = oauthUser.getAttribute("name");
        String providerId = oauthUser.getAttribute("sub"); // Google subject ID

        if (email == null || email.isBlank()) {
            throw new OAuth2AuthenticationException(
                new OAuth2Error("missing_email"),
                "Google did not return an email address. " +
                "Ensure the 'email' scope is requested."
            );
        }

        // 2. Find or create the local user record
        User user = userRepository.findByEmail(email).orElseGet(() -> {
            User newUser = new User();
            newUser.setEmail(email);
            newUser.setFullName(name != null && !name.isBlank() ? name : email);
            newUser.setUsername(deriveUniqueUsername(email));
            newUser.setAuthProvider(User.AuthProvider.GOOGLE);
            newUser.setProviderId(providerId);
            // No password for Google-only accounts
            return userRepository.save(newUser);
        });

        // 3. If the user registered with a password before, update their provider info
        if (user.getAuthProvider() == User.AuthProvider.LOCAL) {
            user.setAuthProvider(User.AuthProvider.GOOGLE);
            user.setProviderId(providerId);
            userRepository.save(user);
        }

        // 4. Build a principal whose name attribute key is "email" so that
        //    SecurityContextHolder.getContext().getAuthentication().getName()
        //    returns the email — consistent with password-login principals.
        Map<String, Object> attributes = new HashMap<>(oauthUser.getAttributes());
        // Ensure "email" key is present even if Google returns it under a different name
        attributes.put("email", email);

        return new DefaultOAuth2User(
            Collections.singleton(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())),
            attributes,
            "email"   // <-- this is the nameAttributeKey; getName() will return email
        );
    }

    /**
     * Derives a username from the email local part (before '@'), replacing
     * non-alphanumeric characters with underscores, then appending a numeric
     * suffix until the result is unique in the database.
     */
    private String deriveUniqueUsername(String email) {
        String base = email.split("@")[0]
                          .replaceAll("[^a-zA-Z0-9_]", "_")
                          .toLowerCase();
        // Enforce minimum length
        if (base.length() < 3) base = base + "user";

        String candidate = base;
        int counter = 1;
        while (userRepository.existsByUsername(candidate)) {
            candidate = base + counter++;
        }
        return candidate;
    }
}

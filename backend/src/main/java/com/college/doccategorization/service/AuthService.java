package com.college.doccategorization.service;

import com.college.doccategorization.dto.LoginRequest;
import com.college.doccategorization.dto.RegisterRequest;
import com.college.doccategorization.dto.UserResponse;
import com.college.doccategorization.entity.User;
import com.college.doccategorization.exception.BadRequestException;
import com.college.doccategorization.exception.ResourceNotFoundException;
import com.college.doccategorization.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business logic for user registration and login.
 *
 * <p>Important session note: login() must NOT be @Transactional(readOnly=true).
 * The SecurityContext must be fully committed to the HTTP session before the
 * response is sent. A read-only transaction completes before the response is
 * flushed, so the session-bound context would never be persisted, causing
 * every subsequent /api/auth/me call to return 401.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;

    // Spring Security's built-in repository for saving the SecurityContext in the HTTP session
    private final HttpSessionSecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();

    // Use the holder strategy so the context is created correctly for the current thread
    private final SecurityContextHolderStrategy securityContextHolderStrategy =
            SecurityContextHolder.getContextHolderStrategy();

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
    }

    // -------------------------------------------------------------------------
    // Registration
    // -------------------------------------------------------------------------

    /**
     * Registers a new local (password-based) user account.
     *
     * @throws BadRequestException if passwords do not match, email or username is taken
     */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        // 1. Password confirmation check
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("Passwords do not match");
        }

        // 2. Duplicate email check
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BadRequestException("Email address is already registered");
        }

        // 3. Duplicate username check
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new BadRequestException("Username is already taken");
        }

        // 4. Build and persist user
        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setUsername(request.getUsername().trim());
        user.setEmail(request.getEmail().toLowerCase().trim());
        // BCrypt-hash the password before saving – never store plain text
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setAuthProvider(User.AuthProvider.LOCAL);
        user.setRole(User.Role.USER);

        User saved = userRepository.save(user);
        return UserResponse.from(saved);
    }

    // -------------------------------------------------------------------------
    // Login
    // -------------------------------------------------------------------------

    /**
     * Authenticates the user using email/username and password, then
     * <strong>explicitly saves the SecurityContext to the HTTP session</strong>
     * so that subsequent requests carrying the JSESSIONID cookie are
     * recognised as authenticated.
     *
     * <p>This method must NOT be annotated with {@code @Transactional(readOnly=true)}.
     * A read-only transaction commits before the response is written, which means
     * {@link HttpSessionSecurityContextRepository#saveContext} would never run
     * and every call to {@code /api/auth/me} would return 401.
     *
     * @return UserResponse for the authenticated user
     */
    public UserResponse login(LoginRequest request,
                              HttpServletRequest httpRequest,
                              HttpServletResponse httpResponse) {

        // 1. Authenticate credentials via Spring Security (BCrypt check inside)
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getIdentifier(),
                        request.getPassword()
                )
        );

        // 2. Build a SecurityContext and populate it
        SecurityContext context = securityContextHolderStrategy.createEmptyContext();
        context.setAuthentication(authentication);

        // 3. Set the context on the current thread
        securityContextHolderStrategy.setContext(context);

        // 4. Explicitly save the context into the HTTP session.
        //    This is what Spring Security's UsernamePasswordAuthenticationFilter
        //    does internally. Because our login is a REST endpoint (not a form
        //    login filter), we must call it manually.
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        // 5. Load and return user data
        String email = authentication.getName(); // principal name is the email
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return UserResponse.from(user);
    }

    // -------------------------------------------------------------------------
    // Current user
    // -------------------------------------------------------------------------

    /**
     * Returns the profile of the currently authenticated user.
     * Called by GET /api/auth/me – the SecurityContext is already populated
     * by Spring Security's session filter at this point.
     *
     * <p>Works for both authentication methods:
     * <ul>
     *   <li>Password login: principal name = email (set by CustomUserDetailsService)</li>
     *   <li>Google OIDC login: principal name = email (set via nameAttributeKey="email"
     *       in CustomOidcUserService)</li>
     * </ul>
     */
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()
                || "anonymousUser".equals(auth.getPrincipal())) {
            throw new ResourceNotFoundException("No authenticated user in current session");
        }
        // getName() returns the email for both password and Google OIDC login
        String email = auth.getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                    "Authenticated user not found in database for principal: " + email));
        return UserResponse.from(user);
    }
}

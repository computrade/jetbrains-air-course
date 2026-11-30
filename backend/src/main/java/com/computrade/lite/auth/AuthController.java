package com.computrade.lite.auth;

import com.computrade.lite.api.generated.AuthApi;
import com.computrade.lite.api.generated.model.CurrentUser;
import com.computrade.lite.api.generated.model.ErrorMessage;
import com.computrade.lite.api.generated.model.LoginRequest;
import com.computrade.lite.portfolio.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController implements AuthApi {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);
    private static final String INVALID = "Invalid username or password";

    private final AuthenticationManager authenticationManager;
    private final UserRepository users;
    private final HttpServletRequest request;
    private final HttpServletResponse response;
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

    public AuthController(AuthenticationManager authenticationManager, UserRepository users,
                          HttpServletRequest request, HttpServletResponse response) {
        this.authenticationManager = authenticationManager;
        this.users = users;
        this.request = request;
        this.response = response;
    }

    @Override
    public ResponseEntity<CurrentUser> login(LoginRequest loginRequest) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(
                            loginRequest.getUsername(), loginRequest.getPassword()));
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            // new session id after login (session fixation protection)
            if (request.getSession(false) != null) {
                request.changeSessionId();
            }
            securityContextRepository.saveContext(context, request, response);
            return ResponseEntity.ok(toCurrentUser(authentication.getName()));
        } catch (AuthenticationException e) {
            log.warn("Failed login for username '{}'", loginRequest.getUsername());
            throw new BadLoginException();
        }
    }

    @ExceptionHandler(BadLoginException.class)
    public ResponseEntity<ErrorMessage> handleBadLogin() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ErrorMessage(INVALID));
    }

    private static class BadLoginException extends RuntimeException {
        BadLoginException() {
            super(null, null, false, false);
        }
    }

    @Override
    public ResponseEntity<CurrentUser> getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(toCurrentUser(authentication.getName()));
    }

    @Override
    public ResponseEntity<Void> logout() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        new SecurityContextLogoutHandler().logout(request, response, authentication);
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        jakarta.servlet.http.Cookie cookie = new jakarta.servlet.http.Cookie("JSESSIONID", "");
        cookie.setPath(request.getContextPath().isEmpty() ? "/" : request.getContextPath());
        cookie.setMaxAge(0);
        cookie.setHttpOnly(true);
        response.addCookie(cookie);
        return ResponseEntity.noContent().build();
    }

    private CurrentUser toCurrentUser(String username) {
        String displayName = users.findByUsername(username)
                .map(u -> u.getDisplayName())
                .orElse(username);
        return new CurrentUser(username, displayName);
    }
}

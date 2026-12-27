package com.safetyalert.users.auth;

import com.safetyalert.users.account.Role;
import com.safetyalert.users.account.User;
import com.safetyalert.users.account.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;
    private final String dummyHash;

    AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokens) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.dummyHash = passwordEncoder.encode("unused-password");
    }

    User register(String email, String password, String fullName, String phone) {
        String normalized = User.normalizeEmail(email);
        if (users.existsByEmail(normalized)) {
            throw emailTaken();
        }
        try {
            // Self-registration always creates a CITIZEN; only an admin can grant other roles.
            return users.saveAndFlush(
                    new User(normalized, passwordEncoder.encode(password), fullName, phone, Role.CITIZEN));
        } catch (DataIntegrityViolationException e) {
            // Two simultaneous registrations: the unique constraint decides.
            throw emailTaken();
        }
    }

    TokenService.AccessToken login(String email, String password) {
        User user = users.findByEmail(User.normalizeEmail(email)).orElse(null);
        // Always run one hash comparison so response time does not reveal whether the email exists.
        boolean matches = passwordEncoder.matches(password, user != null ? user.getPasswordHash() : dummyHash);
        if (user == null || !matches) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        return tokens.issue(user);
    }

    private static ResponseStatusException emailTaken() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
    }
}

package com.cyberguard.service;

import com.cyberguard.dto.AuthDtos.*;
import com.cyberguard.dto.UserDto;
import com.cyberguard.exception.ApiException;
import com.cyberguard.model.Role;
import com.cyberguard.model.User;
import com.cyberguard.repository.UserRepository;
import com.cyberguard.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class AuthService {
    private static final int MAX_FAILED_ATTEMPTS = 5;

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final ActivityService activity;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, ActivityService activity) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.activity = activity;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (users.existsByEmailIgnoreCase(req.email())) {
            throw new ApiException(HttpStatus.CONFLICT, "Un compte existe déjà avec cet email");
        }
        User u = new User();
        u.setFullName(req.fullName().trim());
        u.setEmail(req.email().trim().toLowerCase());
        u.setPassword(encoder.encode(req.password()));
        u.setCompany(req.company());
        u.setRole(Role.CLIENT);
        u.setPasswordChangedAt(LocalDateTime.now());
        u.setLastLogin(LocalDateTime.now());
        users.save(u);
        activity.log(u, "REGISTER", "Création du compte");
        return new AuthResponse(jwt.generateToken(u.getEmail(), u.getRole().name()), UserDto.from(u));
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse login(LoginRequest req) {
        User u = users.findByEmailIgnoreCase(req.email().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Email ou mot de passe incorrect"));
        if (!u.isEnabled()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Compte désactivé. Contactez un administrateur.");
        }
        if (!encoder.matches(req.password(), u.getPassword())) {
            u.setFailedLoginAttempts(u.getFailedLoginAttempts() + 1);
            if (u.getFailedLoginAttempts() >= MAX_FAILED_ATTEMPTS) {
                u.setEnabled(false);
                activity.log(u, "SECURITY", "Compte verrouillé après " + MAX_FAILED_ATTEMPTS + " échecs de connexion");
            }
            users.save(u);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Email ou mot de passe incorrect");
        }
        u.setFailedLoginAttempts(0);
        u.setLastLogin(LocalDateTime.now());
        users.save(u);
        activity.log(u, "LOGIN", "Connexion réussie");
        return new AuthResponse(jwt.generateToken(u.getEmail(), u.getRole().name()), UserDto.from(u));
    }
}

package com.cyberguard.service;

import com.cyberguard.dto.ProfileDtos.*;
import com.cyberguard.dto.UserDto;
import com.cyberguard.exception.ApiException;
import com.cyberguard.model.ActivityLog;
import com.cyberguard.model.User;
import com.cyberguard.repository.ActivityLogRepository;
import com.cyberguard.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class ProfileService {
    private static final List<String> SECURITY_TYPES = List.of("LOGIN", "PASSWORD_CHANGE", "SECURITY", "REGISTER");

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final ActivityService activity;
    private final ActivityLogRepository logs;

    public ProfileService(UserRepository users, PasswordEncoder encoder, ActivityService activity,
                          ActivityLogRepository logs) {
        this.users = users;
        this.encoder = encoder;
        this.activity = activity;
        this.logs = logs;
    }

    @Transactional
    public UserDto update(User u, UpdateProfileRequest req) {
        u.setFullName(req.fullName().trim());
        u.setPhone(req.phone());
        u.setCompany(req.company());
        u.setJobTitle(req.jobTitle());
        users.save(u);
        activity.log(u, "PROFILE_UPDATE", "Mise à jour des informations personnelles");
        return UserDto.from(u);
    }

    @Transactional
    public void changePassword(User u, ChangePasswordRequest req) {
        if (!encoder.matches(req.currentPassword(), u.getPassword())) {
            throw ApiException.badRequest("Mot de passe actuel incorrect");
        }
        String pwd = req.newPassword();
        if (!pwd.matches(".*[A-Z].*") || !pwd.matches(".*[a-z].*") || !pwd.matches(".*\\d.*")) {
            throw ApiException.badRequest("Le mot de passe doit contenir une majuscule, une minuscule et un chiffre");
        }
        u.setPassword(encoder.encode(pwd));
        u.setPasswordChangedAt(LocalDateTime.now());
        users.save(u);
        activity.log(u, "PASSWORD_CHANGE", "Mot de passe modifié");
    }

    @Transactional
    public UserDto updatePreferences(User u, PreferencesRequest req) {
        if (req.language() != null) u.setLanguage(req.language());
        if (req.theme() != null) u.setTheme(req.theme());
        if (req.emailNotifications() != null) u.setEmailNotifications(req.emailNotifications());
        if (req.alertNotifications() != null) u.setAlertNotifications(req.alertNotifications());
        users.save(u);
        activity.log(u, "PROFILE_UPDATE", "Mise à jour des préférences");
        return UserDto.from(u);
    }

    @Transactional
    public UserDto updateSecurity(User u, SecurityRequest req) {
        if (req.twoFactorEnabled() != null) {
            u.setTwoFactorEnabled(req.twoFactorEnabled());
            activity.log(u, "SECURITY", req.twoFactorEnabled()
                    ? "Authentification à deux facteurs activée" : "Authentification à deux facteurs désactivée");
        }
        users.save(u);
        return UserDto.from(u);
    }

    /** Synthèse de la sécurité du compte : score + recommandations + historique de connexion. */
    public Map<String, Object> securityOverview(User u) {
        int score = 40;
        List<String> tips = new ArrayList<>();
        if (u.isTwoFactorEnabled()) score += 35;
        else tips.add("Activez l'authentification à deux facteurs (2FA).");
        LocalDateTime changed = u.getPasswordChangedAt();
        if (changed != null && ChronoUnit.DAYS.between(changed, LocalDateTime.now()) < 90) score += 15;
        else tips.add("Changez votre mot de passe (dernier changement il y a plus de 90 jours).");
        if (u.getPhone() != null && !u.getPhone().isBlank()) score += 10;
        else tips.add("Ajoutez un numéro de téléphone de récupération.");

        List<ActivityLog> history = logs.findTop10ByUserAndTypeInOrderByCreatedAtDesc(u, SECURITY_TYPES);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("score", Math.min(score, 100));
        res.put("twoFactorEnabled", u.isTwoFactorEnabled());
        res.put("passwordChangedAt", u.getPasswordChangedAt());
        res.put("lastLogin", u.getLastLogin());
        res.put("recommendations", tips);
        res.put("history", history);
        return res;
    }
}

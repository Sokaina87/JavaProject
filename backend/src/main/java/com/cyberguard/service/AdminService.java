package com.cyberguard.service;

import com.cyberguard.dto.AdminDtos.*;
import com.cyberguard.dto.UserDto;
import com.cyberguard.exception.ApiException;
import com.cyberguard.model.DataSource;
import com.cyberguard.model.Role;
import com.cyberguard.model.User;
import com.cyberguard.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class AdminService {
    private static final Set<String> SOURCE_TYPES = Set.of("NVD", "PHISHTANK", "MITRE", "CUSTOM");

    private final UserRepository users;
    private final EmailAnalysisRepository emails;
    private final UrlCheckRepository urls;
    private final ThreatAlertRepository alerts;
    private final ActivityLogRepository logs;
    private final DataSourceRepository sources;
    private final PasswordEncoder encoder;
    private final ActivityService activity;
    private final RecommendationFeedbackRepository feedbacks;

    public AdminService(UserRepository users, EmailAnalysisRepository emails, UrlCheckRepository urls,
                        ThreatAlertRepository alerts, ActivityLogRepository logs, DataSourceRepository sources,
                        PasswordEncoder encoder, ActivityService activity,
                        RecommendationFeedbackRepository feedbacks) {
        this.users = users;
        this.emails = emails;
        this.urls = urls;
        this.alerts = alerts;
        this.logs = logs;
        this.sources = sources;
        this.encoder = encoder;
        this.activity = activity;
        this.feedbacks = feedbacks;
    }

    // ------------------------------------------------------------ Utilisateurs
    public List<UserDto> listUsers(String q, String role, Boolean enabled) {
        String query = q == null ? "" : q.toLowerCase(Locale.ROOT).trim();
        return users.findAllByOrderByCreatedAtDesc().stream()
                .filter(u -> query.isEmpty() || u.getFullName().toLowerCase(Locale.ROOT).contains(query)
                        || u.getEmail().toLowerCase(Locale.ROOT).contains(query)
                        || (u.getCompany() != null && u.getCompany().toLowerCase(Locale.ROOT).contains(query)))
                .filter(u -> role == null || role.isBlank() || u.getRole().name().equalsIgnoreCase(role))
                .filter(u -> enabled == null || u.isEnabled() == enabled)
                .map(UserDto::from)
                .toList();
    }

    @Transactional
    public UserDto createUser(User admin, CreateUserRequest req) {
        if (users.existsByEmailIgnoreCase(req.email())) {
            throw new ApiException(HttpStatus.CONFLICT, "Un compte existe déjà avec cet email");
        }
        User u = new User();
        u.setFullName(req.fullName().trim());
        u.setEmail(req.email().trim().toLowerCase(Locale.ROOT));
        u.setPassword(encoder.encode(req.password()));
        u.setRole(parseRole(req.role()));
        u.setCompany(req.company());
        u.setPasswordChangedAt(LocalDateTime.now());
        users.save(u);
        activity.log(admin, "ADMIN_ACTION", "Création de l'utilisateur " + u.getEmail() + " (" + u.getRole() + ")");
        return UserDto.from(u);
    }

    @Transactional
    public UserDto updateUser(User admin, Long id, UpdateUserRequest req) {
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("Utilisateur introuvable"));
        boolean self = u.getId().equals(admin.getId());
        if (req.fullName() != null && !req.fullName().isBlank()) u.setFullName(req.fullName().trim());
        if (req.company() != null) u.setCompany(req.company());
        if (req.role() != null) {
            if (self && parseRole(req.role()) != Role.ADMIN) throw ApiException.badRequest("Vous ne pouvez pas retirer votre propre rôle administrateur");
            u.setRole(parseRole(req.role()));
        }
        if (req.enabled() != null) {
            if (self && !req.enabled()) throw ApiException.badRequest("Vous ne pouvez pas désactiver votre propre compte");
            u.setEnabled(req.enabled());
            if (req.enabled()) u.setFailedLoginAttempts(0);
        }
        users.save(u);
        activity.log(admin, "ADMIN_ACTION", "Modification de l'utilisateur " + u.getEmail());
        return UserDto.from(u);
    }

    @Transactional
    public void deleteUser(User admin, Long id) {
        User u = users.findById(id).orElseThrow(() -> ApiException.notFound("Utilisateur introuvable"));
        if (u.getId().equals(admin.getId())) throw ApiException.badRequest("Vous ne pouvez pas supprimer votre propre compte");
        emails.deleteByUser(u);
        urls.deleteByUser(u);
        alerts.deleteByUser(u);
        logs.deleteByUser(u);
        feedbacks.deleteByUser(u);
        users.delete(u);
        activity.log(admin, "ADMIN_ACTION", "Suppression de l'utilisateur " + u.getEmail());
    }

    private static Role parseRole(String role) {
        if (role == null || role.isBlank()) return Role.CLIENT;
        try {
            return Role.valueOf(role.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Rôle invalide : " + role);
        }
    }

    // ------------------------------------------------------- Sources de données
    public List<DataSource> listSources() {
        return sources.findAllByOrderByIdAsc();
    }

    @Transactional
    public DataSource createSource(User admin, DataSourceRequest req) {
        DataSource ds = new DataSource();
        apply(ds, req);
        sources.save(ds);
        activity.log(admin, "ADMIN_ACTION", "Ajout de la source de données " + ds.getName());
        return ds;
    }

    @Transactional
    public DataSource updateSource(User admin, Long id, DataSourceRequest req) {
        DataSource ds = sources.findById(id).orElseThrow(() -> ApiException.notFound("Source introuvable"));
        apply(ds, req);
        if (!ds.isEnabled()) ds.setStatus("DISABLED");
        else if ("DISABLED".equals(ds.getStatus())) ds.setStatus(ds.getLastSync() == null ? "NEVER_SYNCED" : "ACTIVE");
        sources.save(ds);
        activity.log(admin, "ADMIN_ACTION", "Modification de la source de données " + ds.getName());
        return ds;
    }

    @Transactional
    public void deleteSource(User admin, Long id) {
        DataSource ds = sources.findById(id).orElseThrow(() -> ApiException.notFound("Source introuvable"));
        sources.delete(ds);
        activity.log(admin, "ADMIN_ACTION", "Suppression de la source de données " + ds.getName());
    }

    private static void apply(DataSource ds, DataSourceRequest req) {
        String type = req.type().toUpperCase(Locale.ROOT);
        if (!SOURCE_TYPES.contains(type)) throw ApiException.badRequest("Type invalide (NVD, PHISHTANK, MITRE, CUSTOM)");
        ds.setName(req.name().trim());
        ds.setType(type);
        ds.setUrl(req.url());
        ds.setDescription(req.description());
        // Clé API : conservée si le champ est laissé vide lors d'une modification
        if (req.apiKey() != null && !req.apiKey().isBlank()) ds.setApiKey(req.apiKey().trim());
        if (req.enabled() != null) ds.setEnabled(req.enabled());
        if (req.syncIntervalHours() != null) ds.setSyncIntervalHours(Math.max(1, req.syncIntervalHours()));
    }
}

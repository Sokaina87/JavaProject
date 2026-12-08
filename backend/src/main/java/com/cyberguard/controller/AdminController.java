package com.cyberguard.controller;

import com.cyberguard.dto.AdminDtos.*;
import com.cyberguard.dto.UserDto;
import com.cyberguard.model.DataSource;
import com.cyberguard.security.CurrentUser;
import com.cyberguard.service.ActivityService;
import com.cyberguard.service.AdminService;
import com.cyberguard.service.DataSyncService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Espace administrateur : gestion des utilisateurs et des sources de données (réservé au rôle ADMIN). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final CurrentUser current;
    private final AdminService admin;
    private final DataSyncService sync;
    private final ActivityService activity;

    public AdminController(CurrentUser current, AdminService admin, DataSyncService sync, ActivityService activity) {
        this.current = current;
        this.admin = admin;
        this.sync = sync;
        this.activity = activity;
    }

    // --- Users Management
    @GetMapping("/users")
    public List<UserDto> users(@RequestParam(required = false) String q,
                               @RequestParam(required = false) String role,
                               @RequestParam(required = false) Boolean enabled) {
        return admin.listUsers(q, role, enabled);
    }

    @PostMapping("/users")
    public UserDto createUser(@Valid @RequestBody CreateUserRequest req) {
        return admin.createUser(current.get(), req);
    }

    @PutMapping("/users/{id}")
    public UserDto updateUser(@PathVariable Long id, @RequestBody UpdateUserRequest req) {
        return admin.updateUser(current.get(), id, req);
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        admin.deleteUser(current.get(), id);
        return ResponseEntity.noContent().build();
    }

    // --- Data Sources
    @GetMapping("/data-sources")
    public List<DataSource> sources() {
        return admin.listSources();
    }

    @PostMapping("/data-sources")
    public DataSource createSource(@Valid @RequestBody DataSourceRequest req) {
        return admin.createSource(current.get(), req);
    }

    @PutMapping("/data-sources/{id}")
    public DataSource updateSource(@PathVariable Long id, @Valid @RequestBody DataSourceRequest req) {
        return admin.updateSource(current.get(), id, req);
    }

    @DeleteMapping("/data-sources/{id}")
    public ResponseEntity<Void> deleteSource(@PathVariable Long id) {
        admin.deleteSource(current.get(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/data-sources/{id}/sync")
    public DataSource syncSource(@PathVariable Long id) {
        DataSource ds = sync.sync(id);
        activity.log(current.get(), "DATA_SYNC", "Synchronisation de " + ds.getName() + " : " + ds.getStatus());
        return ds;
    }
}

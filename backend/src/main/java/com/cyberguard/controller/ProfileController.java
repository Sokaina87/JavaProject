package com.cyberguard.controller;

import com.cyberguard.dto.ProfileDtos.*;
import com.cyberguard.dto.UserDto;
import com.cyberguard.security.CurrentUser;
import com.cyberguard.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Profil (client et administrateur) : informations, modification, sécurité, préférences. */
@RestController
@RequestMapping("/api/profile")
public class ProfileController {
    private final CurrentUser current;
    private final ProfileService profile;

    public ProfileController(CurrentUser current, ProfileService profile) {
        this.current = current;
        this.profile = profile;
    }

    @GetMapping
    public UserDto me() {
        return UserDto.from(current.get());
    }

    @PutMapping
    public UserDto update(@Valid @RequestBody UpdateProfileRequest req) {
        return profile.update(current.get(), req);
    }

    @PutMapping("/password")
    public Map<String, String> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        profile.changePassword(current.get(), req);
        return Map.of("message", "Mot de passe modifié avec succès");
    }

    @PutMapping("/preferences")
    public UserDto preferences(@RequestBody PreferencesRequest req) {
        return profile.updatePreferences(current.get(), req);
    }

    @GetMapping("/security")
    public Map<String, Object> security() {
        return profile.securityOverview(current.get());
    }

    @PutMapping("/security")
    public UserDto updateSecurity(@RequestBody SecurityRequest req) {
        return profile.updateSecurity(current.get(), req);
    }
}

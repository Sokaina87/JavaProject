package com.cyberguard.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class ProfileDtos {
    private ProfileDtos() {}

    public record UpdateProfileRequest(@NotBlank @Size(max = 100) String fullName,
                                       String phone, String company, String jobTitle) {}

    public record ChangePasswordRequest(@NotBlank String currentPassword,
                                        @NotBlank @Size(min = 8, message = "doit contenir au moins 8 caractères")
                                        String newPassword) {}

    public record PreferencesRequest(String language, String theme,
                                     Boolean emailNotifications, Boolean alertNotifications) {}

    public record SecurityRequest(Boolean twoFactorEnabled) {}
}

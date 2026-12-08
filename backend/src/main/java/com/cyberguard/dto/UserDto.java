package com.cyberguard.dto;

import com.cyberguard.model.User;
import java.time.LocalDateTime;

public record UserDto(
        Long id, String fullName, String email, String role, String phone, String company, String jobTitle,
        String language, String theme, boolean emailNotifications, boolean alertNotifications,
        boolean twoFactorEnabled, boolean enabled, LocalDateTime createdAt, LocalDateTime lastLogin,
        LocalDateTime passwordChangedAt) {

    public static UserDto from(User u) {
        return new UserDto(u.getId(), u.getFullName(), u.getEmail(), u.getRole().name(), u.getPhone(),
                u.getCompany(), u.getJobTitle(), u.getLanguage(), u.getTheme(), u.isEmailNotifications(),
                u.isAlertNotifications(), u.isTwoFactorEnabled(), u.isEnabled(), u.getCreatedAt(),
                u.getLastLogin(), u.getPasswordChangedAt());
    }
}

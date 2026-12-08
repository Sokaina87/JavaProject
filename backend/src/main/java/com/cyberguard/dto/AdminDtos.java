package com.cyberguard.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AdminDtos {
    private AdminDtos() {}

    public record CreateUserRequest(@NotBlank String fullName, @NotBlank @Email String email,
                                    @NotBlank @Size(min = 8) String password, String role, String company) {}

    public record UpdateUserRequest(String fullName, String role, Boolean enabled, String company) {}

    public record DataSourceRequest(@NotBlank String name, @NotBlank String type, String url, String apiKey,
                                    String description, Boolean enabled, Integer syncIntervalHours) {}
}

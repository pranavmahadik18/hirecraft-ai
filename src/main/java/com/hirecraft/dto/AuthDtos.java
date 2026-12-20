package com.hirecraft.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {
    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank @Size(min = 2, max = 80) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 128) String password) {}

    public record LoginRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 128) String password) {}

    public record ProfileRequest(
            @NotBlank @Size(min = 2, max = 80) String name,
            @Size(max = 120) String headline) {}

    public record UserView(String id, String name, String email, String headline) {}
    public record AuthResponse(String token, UserView user) {}
}

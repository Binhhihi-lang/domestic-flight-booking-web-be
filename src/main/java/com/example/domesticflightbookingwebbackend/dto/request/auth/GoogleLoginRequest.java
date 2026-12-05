package com.example.domesticflightbookingwebbackend.dto.request.auth;

import jakarta.validation.constraints.NotBlank;

/** Payload POST /api/auth/google — nhận Google ID Token từ Google Identity Services. */
public record GoogleLoginRequest(
        @NotBlank(message = "Google ID token không được để trống")
        String idToken
) {
}

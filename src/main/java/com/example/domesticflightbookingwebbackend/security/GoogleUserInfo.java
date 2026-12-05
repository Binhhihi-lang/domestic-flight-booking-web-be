package com.example.domesticflightbookingwebbackend.security;

/** Thông tin người dùng đã xác thực trích xuất từ Google ID Token. */
public record GoogleUserInfo(
        String sub,
        String email,
        boolean emailVerified,
        String fullName,
        String avatarUrl
) {
}

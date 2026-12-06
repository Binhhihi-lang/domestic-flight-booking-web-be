package com.example.domesticflightbookingwebbackend.security;

/** Xác thực Google ID Token từ Google Identity Services. */
public interface GoogleTokenVerifier {

    GoogleUserInfo verify(String idToken);
}

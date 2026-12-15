package com.apisentinel.auth.dto;
public record AuthResponse(String tokenType, String accessToken, long expiresInSeconds, UserResponse user) { }

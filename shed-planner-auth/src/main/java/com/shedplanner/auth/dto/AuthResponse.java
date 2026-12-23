package com.shedplanner.auth.dto;

public record AuthResponse(String token, String userId, String username) {}

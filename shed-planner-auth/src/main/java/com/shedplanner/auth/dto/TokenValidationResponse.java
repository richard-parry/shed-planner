package com.shedplanner.auth.dto;

public record TokenValidationResponse(boolean valid, String userId, String username) {}

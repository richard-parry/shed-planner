package com.shedplanner.jsf.dto;

import java.time.Instant;

public record CoachMessageDto(String role, String content, Instant createdAt) {}

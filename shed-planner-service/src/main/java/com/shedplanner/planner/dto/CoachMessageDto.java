package com.shedplanner.planner.dto;

import java.time.Instant;

public record CoachMessageDto(String role, String content, Instant createdAt) {}

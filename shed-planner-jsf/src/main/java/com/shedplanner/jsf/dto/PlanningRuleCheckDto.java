package com.shedplanner.jsf.dto;

public record PlanningRuleCheckDto(
    String ruleName, String status, String requirement, String assessment) {}

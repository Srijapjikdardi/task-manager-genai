package com.taskmanager.task_api.dto;

public record AuthResponse(String token, String tokenType, long expiresInMinutes) {
}

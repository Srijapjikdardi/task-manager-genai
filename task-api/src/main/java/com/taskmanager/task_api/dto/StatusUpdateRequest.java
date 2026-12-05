package com.taskmanager.task_api.dto;

import com.taskmanager.task_api.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record StatusUpdateRequest(@NotNull(message = "status is required") TaskStatus status) {
}

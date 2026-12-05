package com.taskmanager.task_api.error;

import java.time.Instant;
import java.util.Map;

/** Same JSON shape for every error the API returns. */
public record ApiError(Instant timestamp, int status, String error, String message, String path,
                       Map<String, String> fieldErrors) {
}

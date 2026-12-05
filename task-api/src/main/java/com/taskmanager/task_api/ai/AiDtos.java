package com.taskmanager.task_api.ai;

import java.time.LocalDate;
import java.util.List;

/** JSON shapes exchanged with the Python ai-service and returned to API clients. */
public final class AiDtos {

    private AiDtos() {
    }

    // ---- sent to ai-service ----
    public record AiTask(String title, String description, String status, LocalDate dueDate) {
    }

    public record SummarizeRequest(List<AiTask> tasks) {
    }

    public record SubtasksRequest(String title, String description) {
    }

    // ---- received from ai-service ----
    public record AiSummary(String summary, String model) {
    }

    public record AiSubtasks(List<String> subtasks, String model) {
    }

    // ---- returned by the Task API ----
    public record SummaryResponse(String summary, int taskCount, String model) {
    }

    public record SubtasksResponse(Long taskId, List<String> subtasks, String model) {
    }
}

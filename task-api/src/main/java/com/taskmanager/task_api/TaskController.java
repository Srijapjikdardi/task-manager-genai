package com.taskmanager.task_api;

import com.taskmanager.task_api.ai.AiClient;
import com.taskmanager.task_api.ai.AiDtos.SubtasksResponse;
import com.taskmanager.task_api.ai.AiDtos.SummaryResponse;
import com.taskmanager.task_api.dto.PageResponse;
import com.taskmanager.task_api.dto.StatusUpdateRequest;
import com.taskmanager.task_api.dto.TaskMapper;
import com.taskmanager.task_api.dto.TaskRequest;
import com.taskmanager.task_api.dto.TaskResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/tasks")
@SecurityRequirement(name = "bearerAuth")
public class TaskController {

    private static final int SUMMARY_TASK_LIMIT = 50;

    private final TaskService taskService;
    private final AiClient aiClient;

    public TaskController(TaskService taskService, AiClient aiClient) {
        this.taskService = taskService;
        this.aiClient = aiClient;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a task")
    public TaskResponse createTask(Authentication auth, @Valid @RequestBody TaskRequest request) {
        return TaskMapper.toResponse(taskService.createTask(auth.getName(), TaskMapper.toEntity(request)));
    }

    @GetMapping
    @Operation(summary = "List my tasks (paged, optional status filter)")
    public PageResponse<TaskResponse> getTasks(
            Authentication auth,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "page must be >= 0; size must be between 1 and 100");
        }
        Pageable pageable = PageRequest.of(page, size, Sort.by("id"));
        return PageResponse.of(taskService.getTasks(auth.getName(), status, pageable).map(TaskMapper::toResponse));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one of my tasks")
    public TaskResponse getTaskById(Authentication auth, @PathVariable Long id) {
        return TaskMapper.toResponse(taskService.getTaskById(auth.getName(), id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace a task (title, description, due date, optional status)")
    public TaskResponse updateTask(Authentication auth, @PathVariable Long id,
                                   @Valid @RequestBody TaskRequest request) {
        return TaskMapper.toResponse(taskService.updateTask(auth.getName(), id, TaskMapper.toEntity(request)));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Change only the status of a task")
    public TaskResponse updateStatus(Authentication auth, @PathVariable Long id,
                                     @Valid @RequestBody StatusUpdateRequest request) {
        return TaskMapper.toResponse(taskService.updateStatus(auth.getName(), id, request.status()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a task")
    public void deleteTask(Authentication auth, @PathVariable Long id) {
        taskService.deleteTask(auth.getName(), id);
    }

    // ---------- GenAI assistant (calls the Python ai-service) ----------

    @GetMapping("/summary")
    @Operation(summary = "AI summary of my tasks (first 50)")
    public SummaryResponse summary(Authentication auth) {
        List<TaskResponse> tasks = taskService
                .getTasks(auth.getName(), null, PageRequest.of(0, SUMMARY_TASK_LIMIT, Sort.by("id")))
                .map(TaskMapper::toResponse)
                .getContent();
        return aiClient.summarize(tasks);
    }

    @PostMapping("/{id}/subtasks")
    @Operation(summary = "AI-suggested subtasks for one task (suggestions only, nothing is saved)")
    public SubtasksResponse subtasks(Authentication auth, @PathVariable Long id) {
        TaskResponse task = TaskMapper.toResponse(taskService.getTaskById(auth.getName(), id));
        return aiClient.suggestSubtasks(task);
    }
}

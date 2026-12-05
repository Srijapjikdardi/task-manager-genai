package com.taskmanager.task_api;

import com.taskmanager.task_api.dto.TaskRequest;
import com.taskmanager.task_api.dto.TaskResponse;
import com.taskmanager.task_api.dto.TaskMapper;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/tasks")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse createTask(@Valid @RequestBody TaskRequest request) {
        Task task = TaskMapper.toEntity(request);
        return TaskMapper.toResponse(taskService.createTask(task));
    }

    @GetMapping
    public Page<TaskResponse> getTasks(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "page must be >= 0; size must be between 1 and 100"
            );
        }

        Pageable pageable = PageRequest.of(page, size);

        Page<Task> tasks = status == null
                ? taskService.getTasks(pageable)
                : taskService.getTasksByStatus(status, pageable);

        return tasks.map(TaskMapper::toResponse);
    }

    @GetMapping("/{id}")
    public TaskResponse getTaskById(@PathVariable Long id) {
        return TaskMapper.toResponse(taskService.getTaskById(id));
    }

    @PutMapping("/{id}")
    public TaskResponse updateTask(
            @PathVariable Long id,
            @Valid @RequestBody TaskRequest request) {

        Task updatedTask = TaskMapper.toEntity(request);
        return TaskMapper.toResponse(taskService.updateTask(id, updatedTask));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTask(@PathVariable Long id) {
        taskService.deleteTask(id);
    }
}
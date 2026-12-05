package com.taskmanager.task_api;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Business logic for tasks. Every method takes the logged-in username,
 * so a user can never read or change another user's task.
 */
@Service
@Transactional
public class TaskService {

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;

    public TaskService(TaskRepository taskRepository, UserRepository userRepository) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
    }

    public Task createTask(String username, Task task) {
        AppUser owner = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unknown user"));
        task.setOwner(owner);
        if (task.getStatus() == null) {
            task.setStatus(TaskStatus.TODO);
        }
        return taskRepository.save(task);
    }

    @Transactional(readOnly = true)
    public Page<Task> getTasks(String username, TaskStatus status, Pageable pageable) {
        return status == null
                ? taskRepository.findByOwnerUsername(username, pageable)
                : taskRepository.findByOwnerUsernameAndStatus(username, status, pageable);
    }

    @Transactional(readOnly = true)
    public Task getTaskById(String username, Long id) {
        // 404 (not 403) for other users' tasks, so ids of other users are not revealed
        return taskRepository.findByIdAndOwnerUsername(id, username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Task not found: " + id));
    }

    public Task updateTask(String username, Long id, Task updatedTask) {
        Task existingTask = getTaskById(username, id);
        existingTask.setTitle(updatedTask.getTitle());
        existingTask.setDescription(updatedTask.getDescription());
        existingTask.setDueDate(updatedTask.getDueDate());
        if (updatedTask.getStatus() != null) {
            existingTask.setStatus(updatedTask.getStatus());
        }
        return taskRepository.save(existingTask);
    }

    public Task updateStatus(String username, Long id, TaskStatus status) {
        Task task = getTaskById(username, id);
        task.setStatus(status);
        return taskRepository.save(task);
    }

    public void deleteTask(String username, Long id) {
        taskRepository.delete(getTaskById(username, id));
    }
}

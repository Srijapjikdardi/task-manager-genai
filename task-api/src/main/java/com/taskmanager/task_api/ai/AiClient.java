package com.taskmanager.task_api.ai;

import com.taskmanager.task_api.ai.AiDtos.*;
import com.taskmanager.task_api.dto.TaskResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.List;

/** Talks to the Python FastAPI ai-service over HTTP. */
@Component
public class AiClient {

    private static final Logger log = LoggerFactory.getLogger(AiClient.class);

    private final RestClient restClient;

    public AiClient(@Value("${ai.service.url}") String baseUrl,
                    @Value("${ai.service.timeout-seconds:30}") long timeoutSeconds) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(timeoutSeconds));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public SummaryResponse summarize(List<TaskResponse> tasks) {
        List<AiTask> aiTasks = tasks.stream()
                .map(t -> new AiTask(t.title(), t.description(), t.status().name(), t.dueDate()))
                .toList();
        AiSummary result = post("/summarize", new SummarizeRequest(aiTasks), AiSummary.class);
        return new SummaryResponse(result.summary(), tasks.size(), result.model());
    }

    public SubtasksResponse suggestSubtasks(TaskResponse task) {
        AiSubtasks result = post("/subtasks", new SubtasksRequest(task.title(), task.description()),
                AiSubtasks.class);
        return new SubtasksResponse(task.id(), result.subtasks(), result.model());
    }

    private <T> T post(String path, Object body, Class<T> type) {
        try {
            T result = restClient.post().uri(path)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(type);
            if (result == null) {
                throw new RestClientException("Empty response from ai-service");
            }
            return result;
        } catch (RestClientException e) {
            log.warn("ai-service call {} failed: {}", path, e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "AI assistant is unavailable right now, try again later");
        }
    }
}

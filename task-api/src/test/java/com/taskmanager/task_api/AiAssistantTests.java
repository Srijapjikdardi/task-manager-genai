package com.taskmanager.task_api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Task API -> ai-service integration, using a fake ai-service (JDK HTTP server). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AiAssistantTests {

    static HttpServer fakeAi;
    static final AtomicReference<String> lastSummarizeBody = new AtomicReference<>();

    @DynamicPropertySource
    static void aiUrl(DynamicPropertyRegistry registry) throws IOException {
        fakeAi = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fakeAi.createContext("/summarize", ex -> {
            lastSummarizeBody.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            reply(ex, "{\"summary\":\"You have work to do.\",\"model\":\"fake\"}");
        });
        fakeAi.createContext("/subtasks", ex -> reply(ex, "{\"subtasks\":[\"step one\",\"step two\"],\"model\":\"fake\"}"));
        fakeAi.start();
        registry.add("ai.service.url", () -> "http://127.0.0.1:" + fakeAi.getAddress().getPort());
    }

    static void reply(HttpExchange ex, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(200, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    @AfterAll
    static void stop() { fakeAi.stop(0); }

    @Value("${local.server.port}")
    int port;
    TestHttp http;
    String token;

    @BeforeEach
    void setUp() {
        http = new TestHttp(port);
        token = http.registerAndLogin("ai-" + UUID.randomUUID().toString().substring(0, 8));
    }

    @Test
    void summarySendsOnlyMyTasks() {
        http.send("POST", "/tasks", Map.of("title", "Mine A", "dueDate", "2026-12-20"), token);
        http.send("POST", "/tasks", Map.of("title", "Mine B"), token);
        String other = http.registerAndLogin("ai-other-" + UUID.randomUUID().toString().substring(0, 8));
        http.send("POST", "/tasks", Map.of("title", "Someone else's"), other);

        var res = http.send("GET", "/tasks/summary", null, token);
        assertEquals(200, res.status());
        assertEquals("You have work to do.", res.get("summary"));
        assertEquals(2, ((Number) res.get("taskCount")).intValue());
        assertEquals("fake", res.get("model"));

        String sent = lastSummarizeBody.get();
        assertTrue(sent.contains("Mine A") && sent.contains("Mine B"));
        assertFalse(sent.contains("Someone else's"), "other users' tasks must never reach the AI");
        assertTrue(sent.contains("\"dueDate\":\"2026-12-20\""), "dates sent as ISO strings");
    }

    @Test
    void subtasksForOneTask() {
        var created = http.send("POST", "/tasks", Map.of("title", "Plan trip"), token);
        long id = ((Number) created.get("id")).longValue();

        var res = http.send("POST", "/tasks/" + id + "/subtasks", null, token);
        assertEquals(200, res.status());
        assertEquals(List.of("step one", "step two"), res.get("subtasks"));
        assertEquals(id, ((Number) res.get("taskId")).longValue());

        assertEquals(404, http.send("POST", "/tasks/999999/subtasks", null, token).status());
    }
}

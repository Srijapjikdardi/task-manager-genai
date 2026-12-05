package com.taskmanager.task_api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TaskApiTests {

    @Value("${local.server.port}")
    int port;
    TestHttp http;
    String token;

    @BeforeEach
    void setUp() {
        http = new TestHttp(port);
        token = http.registerAndLogin("user-" + UUID.randomUUID().toString().substring(0, 8));
    }

    private TestHttp.Res create(String title, String status, String due) {
        Map<String, Object> body = new HashMap<>();
        body.put("title", title);
        body.put("description", "desc of " + title);
        if (status != null) body.put("status", status);
        if (due != null) body.put("dueDate", due);
        return http.send("POST", "/tasks", body, token);
    }

    private long id(TestHttp.Res r) { return ((Number) r.get("id")).longValue(); }

    @Test
    void createDefaultsToTodoAndSetsTimestamps() {
        var r = create("Write report", null, "2026-12-31");
        assertEquals(201, r.status());
        assertEquals("TODO", r.get("status"));
        assertEquals("2026-12-31", r.get("dueDate"));
        assertNotNull(r.get("createdAt"));
        assertNotNull(r.get("updatedAt"));
    }

    @Test
    void createWithStatusIsKept() {   // bug fixed: status in the request used to be ignored
        assertEquals("IN_PROGRESS", create("Learn Spring Boot", "IN_PROGRESS", null).get("status"));
    }

    @Test
    void validationErrors() {
        var blank = create("   ", null, null);
        assertEquals(400, blank.status());
        assertNotNull(((Map<?, ?>) blank.get("fieldErrors")).get("title"));

        assertEquals(400, create("x", "FINISHED", null).status(), "unknown status");
        assertEquals(400, create("x", null, "31-12-2026").status(), "bad date format");
        assertEquals(400, http.send("GET", "/tasks?size=0", null, token).status());
        assertEquals(400, http.send("GET", "/tasks?size=101", null, token).status());
        assertEquals(400, http.send("GET", "/tasks?status=NOPE", null, token).status());
    }

    @Test
    void listPagingAndStatusFilter() {
        for (int i = 0; i < 3; i++) create("todo " + i, null, null);
        create("done", "DONE", null);

        var page = http.send("GET", "/tasks?page=0&size=2", null, token);
        assertEquals(200, page.status());
        assertEquals(2, page.content().size());
        assertEquals(4, ((Number) page.get("totalElements")).intValue());

        var done = http.send("GET", "/tasks?status=DONE", null, token);
        assertEquals(1, done.content().size());
        assertEquals("done", done.content().get(0).get("title"));
    }

    @Test
    void getUpdatePatchDelete() {
        long id = id(create("Original", null, null));

        var got = http.send("GET", "/tasks/" + id, null, token);
        assertEquals("Original", got.get("title"));

        var put = http.send("PUT", "/tasks/" + id,
                Map.of("title", "Renamed", "description", "new", "status", "IN_PROGRESS"), token);
        assertEquals(200, put.status());
        assertEquals("Renamed", put.get("title"));
        assertEquals("IN_PROGRESS", put.get("status"));

        var patch = http.send("PATCH", "/tasks/" + id + "/status", Map.of("status", "DONE"), token);
        assertEquals("DONE", patch.get("status"));
        assertEquals("Renamed", patch.get("title"), "PATCH changes only the status");

        assertEquals(400, http.send("PATCH", "/tasks/" + id + "/status", Map.of(), token).status());

        assertEquals(204, http.send("DELETE", "/tasks/" + id, null, token).status());
        assertEquals(404, http.send("GET", "/tasks/" + id, null, token).status());
        assertEquals(404, http.send("DELETE", "/tasks/" + id, null, token).status());
    }

    @Test
    void usersCannotSeeEachOthersTasks() {
        long id = id(create("Private", null, null));
        String other = http.registerAndLogin("other-" + UUID.randomUUID().toString().substring(0, 8));

        assertEquals(404, http.send("GET", "/tasks/" + id, null, other).status());
        assertEquals(404, http.send("PUT", "/tasks/" + id, Map.of("title", "hacked"), other).status());
        assertEquals(404, http.send("DELETE", "/tasks/" + id, null, other).status());
        assertEquals(0, http.send("GET", "/tasks", null, other).content().size());
        assertEquals("Private", http.send("GET", "/tasks/" + id, null, token).get("title"));
    }
}

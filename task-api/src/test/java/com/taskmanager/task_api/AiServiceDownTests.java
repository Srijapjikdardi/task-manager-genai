package com.taskmanager.task_api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** test/resources/application.properties points ai.service.url at a closed port. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AiServiceDownTests {

    @Value("${local.server.port}")
    int port;

    @Test
    void aiDownGives503NotACrash() {
        TestHttp http = new TestHttp(port);
        String token = http.registerAndLogin("down-user");
        var created = http.send("POST", "/tasks", Map.of("title", "x"), token);

        var summary = http.send("GET", "/tasks/summary", null, token);
        assertEquals(503, summary.status());
        assertEquals(503, http.send("POST", "/tasks/" + created.get("id") + "/subtasks", null, token).status());
        assertEquals(200, http.send("GET", "/tasks", null, token).status(), "rest of the API still works");
    }
}

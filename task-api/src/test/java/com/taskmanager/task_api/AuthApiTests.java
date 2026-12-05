package com.taskmanager.task_api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthApiTests {

    @Value("${local.server.port}")
    int port;
    TestHttp http;

    @BeforeEach
    void setUp() { http = new TestHttp(port); }

    @Test
    void registerLoginAndDuplicate() {
        var reg = http.send("POST", "/auth/register", Map.of("username", "Alice", "password", "password123"), null);
        assertEquals(201, reg.status());

        var dup = http.send("POST", "/auth/register", Map.of("username", " alice ", "password", "password123"), null);
        assertEquals(409, dup.status(), "usernames are case-insensitive and trimmed");

        var login = http.send("POST", "/auth/login", Map.of("username", "ALICE", "password", "password123"), null);
        assertEquals(200, login.status());
        assertEquals("Bearer", login.get("tokenType"));
        assertTrue(((String) login.get("token")).split("\\.").length == 3, "JWT has 3 parts");
    }

    @Test
    void wrongPasswordAndUnknownUserGiveSame401() {
        http.send("POST", "/auth/register", Map.of("username", "bob", "password", "password123"), null);
        var wrong = http.send("POST", "/auth/login", Map.of("username", "bob", "password", "nope-nope-nope"), null);
        var unknown = http.send("POST", "/auth/login", Map.of("username", "nobody", "password", "password123"), null);
        assertEquals(401, wrong.status());
        assertEquals(401, unknown.status());
        assertEquals(wrong.get("message"), unknown.get("message"));
    }

    @Test
    void registerValidation() {
        var res = http.send("POST", "/auth/register", Map.of("username", "ab", "password", "short"), null);
        assertEquals(400, res.status());
        @SuppressWarnings("unchecked")
        var fields = (Map<String, String>) res.get("fieldErrors");
        assertTrue(fields.containsKey("username"));
        assertTrue(fields.containsKey("password"));
    }

    @Test
    void tasksNeedAValidToken() {
        assertEquals(401, http.send("GET", "/tasks", null, null).status());
        assertEquals(401, http.send("GET", "/tasks", null, "not.a.jwt").status());
        assertEquals(401, http.send("GET", "/tasks", null,
                "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ4In0.invalidsignature").status());
    }

    @Test
    void publicEndpoints() {
        assertEquals(200, http.send("GET", "/v3/api-docs", null, null).status());
        assertEquals(200, http.send("GET", "/hello", null, null).status());
        // unknown path: 401 without a token (nothing leaks), 404 with a valid token
        assertEquals(401, http.send("GET", "/no-such-endpoint", null, null).status());
        String token = http.registerAndLogin("pub-user");
        assertEquals(404, http.send("GET", "/no-such-endpoint", null, token).status());
        // body that is not valid JSON is a client error (400), never a 500
        assertEquals(400, http.send("POST", "/tasks", "plain text", token).status());
    }
}

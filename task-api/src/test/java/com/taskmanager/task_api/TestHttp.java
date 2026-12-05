package com.taskmanager.task_api;

import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/** Small HTTP helper for tests: never throws on 4xx/5xx, returns status + JSON body. */
class TestHttp {

    record Res(int status, Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> content() { return (List<Map<String, Object>>) body.get("content"); }
        Object get(String key) { return body == null ? null : body.get(key); }
    }

    private final RestClient client;

    TestHttp(int port) {
        // JDK HttpClient supports PATCH (HttpURLConnection does not)
        this.client = RestClient.builder().baseUrl("http://localhost:" + port)
                .requestFactory(new JdkClientHttpRequestFactory()).build();
    }

    Res send(String method, String path, Object json, String token) {
        var spec = client.method(org.springframework.http.HttpMethod.valueOf(method)).uri(path);
        if (token != null) spec = spec.header("Authorization", "Bearer " + token);
        if (json != null) spec = spec.contentType(MediaType.APPLICATION_JSON).body(json);
        ResponseEntity<String> r = spec.retrieve().onStatus(s -> true, (rq, rs) -> { }).toEntity(String.class);
        MediaType type = r.getHeaders().getContentType();
        String text = r.getBody();
        Map<String, Object> body = null;
        if (text != null && type != null && type.isCompatibleWith(MediaType.APPLICATION_JSON)) {
            body = JsonParserFactory.getJsonParser().parseMap(text);
        } else if (text != null) {
            body = Map.of("text", text);   // e.g. /hello returns plain text
        }
        return new Res(r.getStatusCode().value(), body);
    }

    /** Registers a user and returns a JWT for it. */
    String registerAndLogin(String username) {
        send("POST", "/auth/register", Map.of("username", username, "password", "password123"), null);
        Res login = send("POST", "/auth/login", Map.of("username", username, "password", "password123"), null);
        return (String) login.get("token");
    }
}

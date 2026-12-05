package com.taskmanager.task_api;

import com.taskmanager.task_api.security.JwtService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTests {

    private static final String SECRET = "unit-test-secret-unit-test-secret-0123456789";

    @Test
    void roundTrip() {
        JwtService jwt = new JwtService(SECRET, 60);
        assertEquals("alice", jwt.validateAndGetUsername(jwt.createToken("alice")).orElseThrow());
    }

    @Test
    void tamperedOrForeignTokenRejected() {
        String token = new JwtService(SECRET, 60).createToken("alice");
        JwtService other = new JwtService("another-secret-another-secret-0123456789", 60);
        assertTrue(other.validateAndGetUsername(token).isEmpty(), "signed with a different key");

        JwtService jwt = new JwtService(SECRET, 60);
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");
        assertTrue(jwt.validateAndGetUsername(tampered).isEmpty());
        assertTrue(jwt.validateAndGetUsername("garbage").isEmpty());
    }

    @Test
    void expiredTokenRejected() {
        JwtService expired = new JwtService(SECRET, -1);
        assertTrue(expired.validateAndGetUsername(expired.createToken("alice")).isEmpty());
    }

    @Test
    void shortSecretRefused() {
        assertThrows(IllegalStateException.class, () -> new JwtService("too-short", 60));
    }
}

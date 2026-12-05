package com.taskmanager.task_api;

import com.taskmanager.task_api.dto.AuthResponse;
import com.taskmanager.task_api.dto.LoginRequest;
import com.taskmanager.task_api.dto.RegisterRequest;
import com.taskmanager.task_api.security.JwtService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;

    public AuthController(AuthService authService, JwtService jwtService) {
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an account")
    public Map<String, String> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request.getUsername(), request.getPassword());
        return Map.of("message", "User registered successfully");
    }

    @PostMapping("/login")
    @Operation(summary = "Log in and get a JWT (send it as 'Authorization: Bearer <token>')")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        String token = authService.login(request.username(), request.password());
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMinutes());
    }
}

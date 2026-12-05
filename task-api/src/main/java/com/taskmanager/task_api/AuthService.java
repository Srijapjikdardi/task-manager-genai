package com.taskmanager.task_api;

import com.taskmanager.task_api.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public void register(String username, String password) {
        String normalizedUsername = normalize(username);

        if (userRepository.existsByUsername(normalizedUsername)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists");
        }
        userRepository.save(new AppUser(normalizedUsername, passwordEncoder.encode(password)));
    }

    /** Returns a signed JWT if the username and password are correct. */
    public String login(String username, String password) {
        AppUser user = userRepository.findByUsername(normalize(username))
                .filter(u -> passwordEncoder.matches(password, u.getPasswordHash()))
                // same message for "no such user" and "wrong password", so usernames can't be probed
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid username or password"));
        return jwtService.createToken(user.getUsername());
    }

    private static String normalize(String username) {
        return username.trim().toLowerCase();
    }
}

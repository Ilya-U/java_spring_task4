package com.example.moviereviews.service;

import com.example.moviereviews.domain.Role;
import com.example.moviereviews.domain.User;
import com.example.moviereviews.dto.requests.ChangePasswordRequest;
import com.example.moviereviews.dto.requests.RegisterUserRequest;
import com.example.moviereviews.exception.ConflictException;
import com.example.moviereviews.exception.InvalidCurrentPasswordException;
import com.example.moviereviews.exception.NotFoundException;
import com.example.moviereviews.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User register(RegisterUserRequest req) {
        if (req.getUsername() == null || req.getUsername().isBlank()) throw new IllegalArgumentException("username is required");
        if (req.getPassword() == null || req.getPassword().isBlank()) throw new IllegalArgumentException("password is required");
        if (req.getDisplayName() == null || req.getDisplayName().isBlank()) throw new IllegalArgumentException("displayName is required");

        String username = req.getUsername().trim();
        if (users.existsByUsername(username)) {
            throw new ConflictException("Username already registered: " + username);
        }

        User u = new User();
        u.setId(UUID.randomUUID());
        u.setUsername(username);
        u.setPassword(passwordEncoder.encode(req.getPassword()));
        u.setDisplayName(req.getDisplayName().trim());
        u.setRole(Role.USER);
        return users.save(u);
    }

    @Transactional
    public void changePassword(String username, ChangePasswordRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("request body is required");
        }
        if (req.getCurrentPassword() == null || req.getCurrentPassword().isBlank()) {
            throw new IllegalArgumentException("currentPassword is required");
        }
        if (req.getNewPassword() == null || req.getNewPassword().isBlank()) {
            throw new IllegalArgumentException("newPassword is required");
        }

        User u = users.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found: " + username));
        if (!passwordEncoder.matches(req.getCurrentPassword(), u.getPassword())) {
            throw new InvalidCurrentPasswordException("Current password is incorrect");
        }

        u.setPassword(passwordEncoder.encode(req.getNewPassword()));
        users.save(u);
    }

    @Transactional(readOnly = true)
    public User getOrThrow(UUID id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User not found: " + id));
    }
}

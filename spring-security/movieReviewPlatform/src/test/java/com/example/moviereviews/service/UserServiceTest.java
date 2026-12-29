package com.example.moviereviews.service;

import com.example.moviereviews.domain.Role;
import com.example.moviereviews.domain.User;
import com.example.moviereviews.dto.requests.ChangePasswordRequest;
import com.example.moviereviews.dto.requests.RegisterUserRequest;
import com.example.moviereviews.exception.ConflictException;
import com.example.moviereviews.exception.InvalidCurrentPasswordException;
import com.example.moviereviews.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UserServiceTest {

    private UserRepository users;
    private PasswordEncoder encoder;
    private UserService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        encoder = new BCryptPasswordEncoder(4);
        service = new UserService(users, encoder);
    }

    @Test
    void registerStoresBcryptHashAndUserRole() {
        RegisterUserRequest request = registration("alice", "Secret#2026", "Alice");
        when(users.existsByUsername("alice")).thenReturn(false);
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User saved = service.register(request);

        assertThat(saved.getUsername()).isEqualTo("alice");
        assertThat(saved.getDisplayName()).isEqualTo("Alice");
        assertThat(saved.getRole()).isEqualTo(Role.USER);
        assertThat(saved.getPassword()).isNotEqualTo("Secret#2026");
        assertThat(encoder.matches("Secret#2026", saved.getPassword())).isTrue();
        verify(users).save(saved);
    }

    @Test
    void registerRejectsDuplicateUsername() {
        RegisterUserRequest request = registration("alice", "Secret#2026", "Alice");
        when(users.existsByUsername("alice")).thenReturn(true);

        assertThatThrownBy(() -> service.register(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("alice");
        verify(users, never()).save(any());
    }

    @Test
    void changePasswordVerifiesCurrentHashAndStoresNewOne() {
        User user = userWithPassword("Secret#2026");
        when(users.findByUsername("alice")).thenReturn(Optional.of(user));

        service.changePassword("alice", passwordChange("Secret#2026", "NewSecret#2026"));

        assertThat(encoder.matches("NewSecret#2026", user.getPassword())).isTrue();
        assertThat(encoder.matches("Secret#2026", user.getPassword())).isFalse();
        verify(users).save(user);
    }

    @Test
    void changePasswordRejectsWrongCurrentPassword() {
        User user = userWithPassword("Secret#2026");
        when(users.findByUsername("alice")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.changePassword(
                "alice", passwordChange("Wrong#2026", "NewSecret#2026")))
                .isInstanceOf(InvalidCurrentPasswordException.class)
                .hasMessage("Current password is incorrect");
        assertThat(encoder.matches("Secret#2026", user.getPassword())).isTrue();
        verify(users, never()).save(any());
    }

    @Test
    void changePasswordRejectsBlankNewPasswordBeforeLoadingUser() {
        assertThatThrownBy(() -> service.changePassword(
                "alice", passwordChange("Secret#2026", " ")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("newPassword is required");
        verifyNoInteractions(users);
    }

    private User userWithPassword(String rawPassword) {
        User user = new User();
        user.setUsername("alice");
        user.setPassword(encoder.encode(rawPassword));
        return user;
    }

    private ChangePasswordRequest passwordChange(String currentPassword, String newPassword) {
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setCurrentPassword(currentPassword);
        request.setNewPassword(newPassword);
        return request;
    }

    private RegisterUserRequest registration(String username, String password, String displayName) {
        RegisterUserRequest request = new RegisterUserRequest();
        request.setUsername(username);
        request.setPassword(password);
        request.setDisplayName(displayName);
        return request;
    }
}

package com.example.moviereviews.controller;

import com.example.moviereviews.domain.User;
import com.example.moviereviews.dto.requests.ChangePasswordRequest;
import com.example.moviereviews.exception.ConflictException;
import com.example.moviereviews.exception.InvalidCurrentPasswordException;
import com.example.moviereviews.security.JwtService;
import com.example.moviereviews.security.SecurityConfig;
import com.example.moviereviews.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = UserController.class)
@Import(SecurityConfig.class)
class UserControllerTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    UserService userService;

    @MockBean
    UserDetailsService userDetailsService;

    @MockBean
    JwtService jwtService;

    @Test
    void registrationIsPublicAndReturnsCreatedUser() throws Exception {
        UUID id = UUID.fromString("12345678-1234-1234-1234-123456789012");
        User user = new User();
        user.setId(id);
        user.setUsername("newuser");
        user.setDisplayName("New User");
        user.setCreatedAt(OffsetDateTime.parse("2026-12-29T14:37:12+05:00"));
        when(userService.register(any())).thenReturn(user);

        mvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"newuser\",\"password\":\"Secret#2026\",\"displayName\":\"New User\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.username").value("newuser"))
                .andExpect(jsonPath("$.displayName").value("New User"));
    }

    @Test
    void duplicateRegistrationReturnsConflict() throws Exception {
        when(userService.register(any()))
                .thenThrow(new ConflictException("Username already registered: alice"));

        mvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":\"Secret#2026\",\"displayName\":\"Alice\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Username already registered: alice"));
    }

    @Test
    void passwordChangeRequiresAuthentication() throws Exception {
        mvc.perform(put("/api/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Secret#2026\",\"newPassword\":\"NewSecret#2026\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        verifyNoInteractions(userService);
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void passwordChangeUsesAuthenticatedUsername() throws Exception {
        mvc.perform(put("/api/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Secret#2026\",\"newPassword\":\"NewSecret#2026\"}"))
                .andExpect(status().isNoContent());

        verify(userService).changePassword(eq("alice"), any(ChangePasswordRequest.class));
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void passwordChangeRejectsWrongCurrentPassword() throws Exception {
        doThrow(new InvalidCurrentPasswordException("Current password is incorrect"))
                .when(userService).changePassword(eq("alice"), any(ChangePasswordRequest.class));

        mvc.perform(put("/api/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Wrong#2026\",\"newPassword\":\"NewSecret#2026\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CURRENT_PASSWORD"))
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void passwordChangeRejectsBlankNewPassword() throws Exception {
        doThrow(new IllegalArgumentException("newPassword is required"))
                .when(userService).changePassword(eq("alice"), any(ChangePasswordRequest.class));

        mvc.perform(put("/api/users/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Secret#2026\",\"newPassword\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("newPassword is required"));
    }
}

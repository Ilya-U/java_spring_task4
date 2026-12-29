package com.example.moviereviews.security;

import com.example.moviereviews.domain.Role;
import com.example.moviereviews.domain.User;
import com.example.moviereviews.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DatabaseUserDetailsServiceTest {

    private UserRepository users;
    private DatabaseUserDetailsService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        service = new DatabaseUserDetailsService(users);
    }

    @Test
    void loadsPasswordHashAndRoleAuthority() {
        User user = new User();
        user.setUsername("admin");
        user.setPassword("stored-bcrypt-hash");
        user.setRole(Role.ADMIN);
        when(users.findByUsername("admin")).thenReturn(Optional.of(user));

        UserDetails details = service.loadUserByUsername("admin");

        assertThat(details.getUsername()).isEqualTo("admin");
        assertThat(details.getPassword()).isEqualTo("stored-bcrypt-hash");
        assertThat(details.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN");
    }

    @Test
    void unknownUserIsNotLoaded() {
        when(users.findByUsername("missing")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.loadUserByUsername("missing"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}

package com.example.moviereviews.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UserTest {

    @Test
    void newUserHasUserRole() {
        assertThat(new User().getRole()).isEqualTo(Role.USER);
    }
}

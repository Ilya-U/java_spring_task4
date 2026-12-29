package com.example.moviereviews.security;

import com.example.moviereviews.controller.MovieController;
import com.example.moviereviews.dto.MovieDto;
import com.example.moviereviews.service.MovieService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = MovieController.class)
@Import({SecurityConfig.class, JwtService.class})
class SecurityRulesTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtService jwtService;

    @MockBean
    MovieService movieService;

    @MockBean
    UserDetailsService userDetailsService;

    @Test
    void anonymousMovieListReturnsUnauthorized() throws Exception {
        mvc.perform(get("/api/movies"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void userCanReadMovies() throws Exception {
        when(movieService.list(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));

        mvc.perform(get("/api/movies").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "USER")
    void userCannotCreateMovie() throws Exception {
        mvc.perform(post("/api/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"New\",\"year\":2020,\"genres\":[\"Drama\"]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanCreateMovie() throws Exception {
        UUID id = UUID.fromString("12345678-1234-1234-1234-123456789012");
        when(movieService.create(any()))
                .thenReturn(new MovieDto(id, "New", 2020, List.of("Drama"), null));

        mvc.perform(post("/api/movies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"New\",\"year\":2020,\"genres\":[\"Drama\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()));
    }

    @Test
    void validJwtGrantsAccessToMovieList() throws Exception {
        when(movieService.list(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));
        String token = jwtService.generate("alice", "USER").token();

        mvc.perform(get("/api/movies")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void invalidJwtReturnsUnauthorized() throws Exception {
        mvc.perform(get("/api/movies")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }
}

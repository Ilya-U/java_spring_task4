package com.example.moviereviews.controller;

import com.example.moviereviews.domain.Review;
import com.example.moviereviews.domain.User;
import com.example.moviereviews.dto.ReviewDto;
import com.example.moviereviews.dto.requests.CreateReviewRequest;
import com.example.moviereviews.dto.requests.UpdateReviewRequest;
import com.example.moviereviews.exception.ConflictException;
import com.example.moviereviews.repository.ReviewRepository;
import com.example.moviereviews.security.JwtService;
import com.example.moviereviews.security.ReviewSecurity;
import com.example.moviereviews.security.SecurityConfig;
import com.example.moviereviews.service.ReviewService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ReviewController.class)
@Import({SecurityConfig.class, ReviewSecurity.class})
class ReviewOwnershipSecurityTest {

    private static final UUID REVIEW_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");

    @Autowired
    MockMvc mvc;

    @MockBean
    ReviewService reviewService;

    @MockBean
    ReviewRepository reviewRepository;

    @MockBean
    UserDetailsService userDetailsService;

    @MockBean
    JwtService jwtService;

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void userCannotUpdateAnotherUsersReview() throws Exception {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(reviewOwnedBy("bob")));

        mvc.perform(put("/api/reviews/" + REVIEW_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"changed\"}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(reviewService);
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void userCanUpdateOwnReview() throws Exception {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(reviewOwnedBy("alice")));
        when(reviewService.update(eq(REVIEW_ID), any(UpdateReviewRequest.class)))
                .thenReturn(new ReviewDto(REVIEW_ID, null, null, 8, "updated", null, null));

        mvc.perform(put("/api/reviews/" + REVIEW_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":8,\"text\":\"updated\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value("updated"));
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void userCannotDeleteAnotherUsersReview() throws Exception {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(reviewOwnedBy("bob")));

        mvc.perform(delete("/api/reviews/" + REVIEW_ID))
                .andExpect(status().isForbidden());

        verifyNoInteractions(reviewService);
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminCanDeleteAnotherUsersReview() throws Exception {
        mvc.perform(delete("/api/reviews/" + REVIEW_ID))
                .andExpect(status().isNoContent());

        verify(reviewService).delete(REVIEW_ID);
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminCannotUpdateAnotherUsersReview() throws Exception {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(reviewOwnedBy("bob")));

        mvc.perform(put("/api/reviews/" + REVIEW_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"changed\"}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(reviewService);
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void duplicateReviewReturnsConflict() throws Exception {
        when(reviewService.create(eq("alice"), any(CreateReviewRequest.class)))
                .thenThrow(new ConflictException("Review already exists for user alice and movie aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));

        mvc.perform(post("/api/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"movieId\":\"aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa\",\"rating\":9,\"text\":\"again\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value(
                        "Review already exists for user alice and movie aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
    }

    private Review reviewOwnedBy(String username) {
        User owner = new User();
        owner.setUsername(username);
        Review review = new Review();
        review.setId(REVIEW_ID);
        review.setUser(owner);
        return review;
    }
}

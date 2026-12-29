package com.example.moviereviews.service;

import com.example.moviereviews.domain.Movie;
import com.example.moviereviews.domain.Review;
import com.example.moviereviews.domain.User;
import com.example.moviereviews.dto.ReviewDto;
import com.example.moviereviews.dto.requests.CreateReviewRequest;
import com.example.moviereviews.dto.requests.UpdateReviewRequest;
import com.example.moviereviews.exception.ConflictException;
import com.example.moviereviews.exception.NotFoundException;
import com.example.moviereviews.repository.MovieRepository;
import com.example.moviereviews.repository.ReviewRepository;
import com.example.moviereviews.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReviewServiceTest {

    private ReviewRepository reviewRepository;
    private MovieRepository movieRepository;
    private UserRepository userRepository;
    private ReviewService service;

    private final UUID movieId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private final UUID userId = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @BeforeEach
    void setUp() {
        reviewRepository = mock(ReviewRepository.class);
        movieRepository = mock(MovieRepository.class);
        userRepository = mock(UserRepository.class);
        service = new ReviewService(reviewRepository, movieRepository, userRepository);
    }

    @Test
    void create_valid_persists_and_returns_dto() {
        Movie movie = new Movie();
        movie.setId(movieId);
        when(movieRepository.findById(movieId)).thenReturn(Optional.of(movie));

        User user = new User();
        user.setId(userId);
        user.setUsername("alice");
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(reviewRepository.existsByMovieAndUser(movie, user)).thenReturn(false);

        when(reviewRepository.saveAndFlush(any(Review.class))).thenAnswer(inv -> {
            Review r = inv.getArgument(0);
            r.setId(UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd"));
            r.setCreatedAt(OffsetDateTime.now());
            return r;
        });

        CreateReviewRequest req = new CreateReviewRequest();
        req.setMovieId(movieId);
        req.setRating(9);
        req.setText("Great!");

        ReviewDto dto = service.create("alice", req);

        assertThat(dto.getId()).isEqualTo(UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd"));
        assertThat(dto.getMovieId()).isEqualTo(movieId);
        assertThat(dto.getUserId()).isEqualTo(userId);
        assertThat(dto.getRating()).isEqualTo(9);
        verify(reviewRepository).saveAndFlush(any(Review.class));
    }

    @Test
    void create_duplicateReview_throwsConflict() {
        Movie movie = new Movie();
        movie.setId(movieId);
        User user = new User();
        user.setId(userId);
        user.setUsername("alice");
        when(movieRepository.findById(movieId)).thenReturn(Optional.of(movie));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(reviewRepository.existsByMovieAndUser(movie, user)).thenReturn(true);

        CreateReviewRequest req = new CreateReviewRequest();
        req.setMovieId(movieId);
        req.setRating(9);
        req.setText("Second review");

        assertThatThrownBy(() -> service.create("alice", req))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_databaseUniqueViolation_throwsConflict() {
        Movie movie = new Movie();
        movie.setId(movieId);
        User user = new User();
        user.setId(userId);
        user.setUsername("alice");
        when(movieRepository.findById(movieId)).thenReturn(Optional.of(movie));
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
        when(reviewRepository.existsByMovieAndUser(movie, user)).thenReturn(false);
        when(reviewRepository.saveAndFlush(any(Review.class)))
                .thenThrow(new DataIntegrityViolationException("uq_reviews_movie_user"));

        CreateReviewRequest req = new CreateReviewRequest();
        req.setMovieId(movieId);
        req.setRating(9);
        req.setText("Concurrent duplicate");

        assertThatThrownBy(() -> service.create("alice", req))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void update_changesRatingAndText() {
        UUID reviewId = UUID.fromString("99999999-9999-9999-9999-999999999999");
        Movie movie = new Movie();
        movie.setId(movieId);
        User owner = new User();
        owner.setId(userId);
        Review r = new Review();
        r.setId(reviewId);
        r.setMovie(movie);
        r.setUser(owner);
        when(reviewRepository.findById(reviewId)).thenReturn(Optional.of(r));
        when(reviewRepository.save(r)).thenReturn(r);

        UpdateReviewRequest req = new UpdateReviewRequest();
        req.setRating(8);
        req.setText("Updated");

        ReviewDto dto = service.update(reviewId, req);

        assertThat(dto.getRating()).isEqualTo(8);
        assertThat(dto.getText()).isEqualTo("Updated");
        verify(reviewRepository).save(r);
    }

    @Test
    void delete_existing_review() {
        UUID reviewId = UUID.fromString("88888888-8888-8888-8888-888888888888");

        Review r = new Review();
        r.setId(reviewId);
        when(reviewRepository.findById(reviewId)).thenReturn(Optional.of(r));

        service.delete(reviewId);

        verify(reviewRepository).deleteById(reviewId);
    }

    @Test
    void create_invalidMovie_notFound() {
        when(movieRepository.findById(movieId)).thenReturn(Optional.empty());

        CreateReviewRequest req = new CreateReviewRequest();
        req.setMovieId(movieId);
        req.setRating(5);

        assertThatThrownBy(() -> service.create("alice", req))
                .isInstanceOf(NotFoundException.class);
    }
}

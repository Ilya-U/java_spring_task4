package com.example.moviereviews.controller;

import com.example.moviereviews.dto.ReviewDto;
import com.example.moviereviews.dto.requests.CreateReviewRequest;
import com.example.moviereviews.dto.requests.UpdateReviewRequest;
import com.example.moviereviews.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.parameters.P;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping
@Tag(name = "Reviews")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/api/movies/{movieId}/reviews")
    @Operation(summary = "List reviews for a movie (paged)")
    public Page<ReviewDto> listByMovie(@PathVariable UUID movieId, Pageable pageable) {
        return reviewService.listByMovie(movieId, pageable);
    }

    @GetMapping("/api/reviews/{id}")
    @Operation(summary = "Get a review by id")
    public ReviewDto get(@PathVariable UUID id) {
        return reviewService.get(id);
    }

    @PostMapping("/api/reviews")
    @Operation(summary = "Create a review for the authenticated user")
    @PreAuthorize("hasAnyRole('USER', 'ADMIN')")
    public ResponseEntity<ReviewDto> create(Authentication authentication,
                                            @RequestBody CreateReviewRequest req) {
        ReviewDto dto = reviewService.create(authentication.getName(), req);
        return ResponseEntity.status(HttpStatus.CREATED).body(dto);
    }

    @PutMapping("/api/reviews/{id}")
    @Operation(summary = "Update a review (owner only)")
    @PreAuthorize("@reviewSecurity.isOwner(#id, authentication.name)")
    public ReviewDto update(@P("id") @PathVariable UUID id,
                            @RequestBody UpdateReviewRequest req) {
        return reviewService.update(id, req);
    }

    @DeleteMapping("/api/reviews/{id}")
    @Operation(summary = "Delete a review (owner or admin)")
    @PreAuthorize("hasRole('ADMIN') or @reviewSecurity.isOwner(#id, authentication.name)")
    public ResponseEntity<Void> delete(@P("id") @PathVariable UUID id) {
        reviewService.delete(id);
        return ResponseEntity.noContent().build();
    }
}

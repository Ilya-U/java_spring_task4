package com.example.moviereviews.security;

import com.example.moviereviews.repository.ReviewRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("reviewSecurity")
public class ReviewSecurity {

    private final ReviewRepository reviews;

    public ReviewSecurity(ReviewRepository reviews) {
        this.reviews = reviews;
    }

    public boolean isOwner(UUID reviewId, String username) {
        if (username == null) {
            return false;
        }
        return reviews.findById(reviewId)
                .map(review -> username.equals(review.getUser().getUsername()))
                .orElse(false);
    }
}

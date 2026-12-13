package net.bugleplanet.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// What the editor sends. The limits are the frontend's (FIELD_LIMITS and MIN_LENGTH), checked again here because the frontend is only a convenience.
// The author, the dates, the views and "featured" are never taken from here.
public record JournalistArticleRequest(
        @NotBlank @Size(min = 5, max = 150, message = "The headline must be 5-150 characters") String title,
        // The Ukrainian name of one of the categories
        @NotBlank @Size(max = 64) String category,
        @NotBlank @Size(min = 20, max = 300, message = "The summary must be 20-300 characters") String excerpt,
        @NotBlank @Size(min = 100, max = 20000, message = "The text must be 100-20000 characters") String content,
        // Id of an uploaded article picture (POST /api/images); missing = no picture
        @Size(max = 20) String imageId,
        @Size(max = 120) String imageCredit,
        // Required when there is a picture: the author confirms the right to publish it
        Boolean rightsConfirmed) {}

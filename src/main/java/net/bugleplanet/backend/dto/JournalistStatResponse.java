package net.bugleplanet.backend.dto;

import java.time.Instant;
import java.util.List;

// One journalist with the numbers and the headlines (newest first)
public record JournalistStatResponse(
        Long id,
        String fullName,
        String email,
        int newsCount,
        long totalViews,
        Instant lastPublishedAt,
        List<MyArticleResponse> articles) {}

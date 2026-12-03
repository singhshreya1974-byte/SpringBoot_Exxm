package com.munim.backend.web.dto;

import java.time.Instant;

public record TranscriptResponse(
        Long id,
        String text,
        String source,
        Double confidence,
        Instant createdAt
) {
}

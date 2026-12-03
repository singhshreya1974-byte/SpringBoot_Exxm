package com.munim.backend.service;

import com.munim.backend.domain.TranscriptSource;

public record TranscriptionResult(
        String text,
        TranscriptSource source,
        Double confidence
) {
}

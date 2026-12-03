package com.munim.backend.parser;

public record ContactCandidate(
        Long id,
        String name,
        String phone,
        int score
) {
}

package com.munim.backend.web.dto;

public record FixtureMessageRequest(
        String messageId,
        String from,
        String type,
        String text,
        String audioUrl
) {
}

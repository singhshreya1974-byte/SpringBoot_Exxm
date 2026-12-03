package com.munim.backend.service;

public record IngestCommand(
        String messageId,
        String from,
        String type,
        String text,
        String mediaReference,
        String rawPayload
) {
}

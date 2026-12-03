package com.munim.backend.service;

import com.munim.backend.web.dto.IngestResponse;

public record IngestOutcome(
        Long messageId,
        String providerMessageId,
        String status,
        boolean duplicate,
        Long contactId,
        Long pendingConfirmationId,
        Long ledgerEntryId,
        String reply,
        String reason
) {
    public IngestResponse toResponse() {
        return new IngestResponse(
                messageId,
                providerMessageId,
                status,
                duplicate,
                contactId,
                pendingConfirmationId,
                ledgerEntryId,
                reply,
                reason
        );
    }
}

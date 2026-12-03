package com.munim.backend.web.dto;

public record IngestResponse(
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
}

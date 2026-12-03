package com.munim.backend.web.dto;

import java.time.Instant;
import java.util.List;

public record AuditMessageResponse(
        Long id,
        String provider,
        String providerMessageId,
        String senderPhone,
        String messageType,
        String status,
        String textBody,
        String replyText,
        String failureReason,
        int duplicateCount,
        Instant receivedAt,
        Instant processedAt,
        Long contactId,
        String contactName,
        TranscriptResponse transcript,
        PendingConfirmationResponse confirmation,
        List<LedgerEntryResponse> ledgerEntries,
        String rawPayload
) {
}

package com.munim.backend.web.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PendingConfirmationResponse(
        Long id,
        Long messageId,
        String status,
        String reason,
        String intentType,
        BigDecimal parsedAmount,
        BigDecimal confirmedAmount,
        String amountCandidates,
        String parsedContactName,
        String candidateContacts,
        String ambiguityCodes,
        String question,
        Instant createdAt,
        Instant resolvedAt,
        Long resultingEntryId,
        String resolutionNote
) {
}

package com.munim.backend.web.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record LedgerEntryResponse(
        Long id,
        Long contactId,
        String contactName,
        String type,
        BigDecimal amount,
        BigDecimal signedAmount,
        String currency,
        String description,
        boolean reversed,
        Long reversalOfEntryId,
        Long reversedByEntryId,
        Long sourceMessageId,
        Long confirmationId,
        boolean amountMatchesParsed,
        String createdBy,
        Instant createdAt
) {
}

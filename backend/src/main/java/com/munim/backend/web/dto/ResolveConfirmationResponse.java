package com.munim.backend.web.dto;

import java.math.BigDecimal;

public record ResolveConfirmationResponse(
        Long confirmationId,
        String status,
        Long ledgerEntryId,
        BigDecimal balance,
        boolean amountMatchesParsed,
        String message
) {
}

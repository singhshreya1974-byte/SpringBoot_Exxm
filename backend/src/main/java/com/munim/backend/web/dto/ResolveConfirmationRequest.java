package com.munim.backend.web.dto;

import com.munim.backend.domain.IntentType;

import java.math.BigDecimal;

public record ResolveConfirmationRequest(
        String action,
        Long contactId,
        BigDecimal amount,
        IntentType type,
        String note
) {
}

package com.munim.backend.web.dto;

import java.math.BigDecimal;

public record ReversalResponse(
        LedgerEntryResponse original,
        LedgerEntryResponse reversal,
        BigDecimal balance
) {
}

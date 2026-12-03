package com.munim.backend.parser;

import com.munim.backend.domain.IntentType;

import java.math.BigDecimal;
import java.util.List;

public record ParsedIntent(
        IntentType type,
        BigDecimal amount,
        String amountRaw,
        List<BigDecimal> amountCandidates,
        String contactName,
        List<ContactCandidate> candidates,
        Long selectedContactId,
        List<String> ambiguities,
        double confidence,
        String normalizedText
) {
}

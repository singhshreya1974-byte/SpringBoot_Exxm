package com.munim.backend.web.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ContactResponse(
        Long id,
        String name,
        String phone,
        List<String> aliases,
        boolean active,
        BigDecimal balance,
        Instant createdAt
) {
}

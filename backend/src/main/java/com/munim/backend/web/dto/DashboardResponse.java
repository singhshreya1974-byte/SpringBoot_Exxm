package com.munim.backend.web.dto;

import java.math.BigDecimal;
import java.util.List;

public record DashboardResponse(
        BigDecimal totalReceivable,
        BigDecimal totalAdvance,
        long contactCount,
        long pendingConfirmations,
        List<ContactResponse> contacts,
        List<AuditMessageResponse> recentMessages
) {
}

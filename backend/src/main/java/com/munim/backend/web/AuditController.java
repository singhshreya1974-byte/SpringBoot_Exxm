package com.munim.backend.web;

import com.munim.backend.domain.MessageStatus;
import com.munim.backend.service.AuditService;
import com.munim.backend.web.dto.AuditMessageResponse;
import com.munim.backend.web.dto.PageResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping("/messages")
    public PageResponse<AuditMessageResponse> messages(
            @RequestParam(required = false) Long contactId,
            @RequestParam(required = false) MessageStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return auditService.list(contactId, status, page, size);
    }

    @GetMapping("/messages/{id}")
    public AuditMessageResponse message(@PathVariable Long id) {
        return auditService.detail(id);
    }
}

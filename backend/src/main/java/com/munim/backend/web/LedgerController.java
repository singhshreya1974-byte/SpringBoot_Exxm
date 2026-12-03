package com.munim.backend.web;

import com.munim.backend.domain.LedgerEntry;
import com.munim.backend.service.LedgerService;
import com.munim.backend.web.dto.LedgerEntryResponse;
import com.munim.backend.web.dto.ReversalResponse;
import com.munim.backend.web.dto.ReverseLedgerRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ledger")
public class LedgerController {

    private final LedgerService ledgerService;

    public LedgerController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @GetMapping("/{id}")
    public LedgerEntryResponse get(@PathVariable Long id) {
        return ledgerService.getEntry(id);
    }

    @PostMapping("/{id}/reverse")
    public ReversalResponse reverse(
            @PathVariable Long id,
            @RequestBody(required = false) ReverseLedgerRequest request
    ) {
        String reason = request == null ? null : request.reason();
        LedgerEntry reversal = ledgerService.reverse(id, reason);
        LedgerEntryResponse original = ledgerService.getEntry(id);
        LedgerEntryResponse reversalResponse = ledgerService.getEntry(reversal.getId());
        return new ReversalResponse(
                original,
                reversalResponse,
                ledgerService.balance(original.contactId())
        );
    }
}

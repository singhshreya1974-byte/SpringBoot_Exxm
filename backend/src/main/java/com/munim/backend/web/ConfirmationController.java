package com.munim.backend.web;

import com.munim.backend.service.ConfirmationService;
import com.munim.backend.web.dto.PendingConfirmationResponse;
import com.munim.backend.web.dto.ResolveConfirmationRequest;
import com.munim.backend.web.dto.ResolveConfirmationResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/confirmations")
public class ConfirmationController {

    private final ConfirmationService confirmationService;

    public ConfirmationController(ConfirmationService confirmationService) {
        this.confirmationService = confirmationService;
    }

    @GetMapping
    public List<PendingConfirmationResponse> pending() {
        return confirmationService.listPending();
    }

    @GetMapping("/{id}")
    public PendingConfirmationResponse get(@PathVariable Long id) {
        return confirmationService.get(id);
    }

    @PostMapping("/{id}/resolve")
    public ResolveConfirmationResponse resolve(
            @PathVariable Long id,
            @RequestBody ResolveConfirmationRequest request
    ) {
        return confirmationService.resolve(id, request);
    }
}

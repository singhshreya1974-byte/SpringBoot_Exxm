package com.munim.backend.service;

import com.munim.backend.domain.ConfirmationStatus;
import com.munim.backend.domain.Contact;
import com.munim.backend.domain.IntentType;
import com.munim.backend.domain.LedgerEntry;
import com.munim.backend.domain.MessageStatus;
import com.munim.backend.domain.PendingConfirmation;
import com.munim.backend.exception.ApiException;
import com.munim.backend.repository.ContactRepository;
import com.munim.backend.repository.PendingConfirmationRepository;
import com.munim.backend.web.dto.PendingConfirmationResponse;
import com.munim.backend.web.dto.ResolveConfirmationRequest;
import com.munim.backend.web.dto.ResolveConfirmationResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ConfirmationService {

    private final PendingConfirmationRepository confirmationRepository;
    private final ContactRepository contactRepository;
    private final LedgerService ledgerService;

    public ConfirmationService(
            PendingConfirmationRepository confirmationRepository,
            ContactRepository contactRepository,
            LedgerService ledgerService
    ) {
        this.confirmationRepository = confirmationRepository;
        this.contactRepository = contactRepository;
        this.ledgerService = ledgerService;
    }

    @Transactional(readOnly = true)
    public List<PendingConfirmationResponse> listPending() {
        return confirmationRepository
                .findByStatusOrderByCreatedAtDescIdDesc(ConfirmationStatus.PENDING)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PendingConfirmationResponse get(Long confirmationId) {
        return toResponse(find(confirmationId));
    }

    @Transactional
    public ResolveConfirmationResponse resolve(Long confirmationId, ResolveConfirmationRequest request) {
        PendingConfirmation pending = find(confirmationId);
        if (pending.getStatus() != ConfirmationStatus.PENDING) {
            throw ApiException.conflict("Confirmation is already " + pending.getStatus().name());
        }

        String action = request.action() == null
                ? "CONFIRM"
                : request.action().trim().toUpperCase(Locale.ROOT);

        if ("CANCEL".equals(action)) {
            return cancel(pending, request.note());
        }
        if (!"CONFIRM".equals(action)) {
            throw ApiException.badRequest("action must be CONFIRM or CANCEL");
        }

        Contact contact = request.contactId() == null
                ? pending.getContact()
                : contactRepository.findById(request.contactId())
                .orElseThrow(() -> ApiException.notFound("Contact not found: " + request.contactId()));

        if (contact == null) {
            throw ApiException.badRequest("contactId is required because the contact was not resolved");
        }
        validateCandidate(pending, contact);

        IntentType type = request.type() == null ? pending.getIntentType() : request.type();
        if (type == null || type == IntentType.UNKNOWN) {
            throw ApiException.badRequest("A confirmed CHARGE or PAYMENT type is required");
        }

        BigDecimal amount = request.amount() == null ? pending.getParsedAmount() : request.amount();
        if (amount == null || amount.signum() <= 0) {
            throw ApiException.badRequest("A positive confirmed amount is required");
        }

        boolean amountMatchesParsed = pending.getParsedAmount() != null
                && pending.getParsedAmount().compareTo(amount) == 0;

        LedgerEntry entry = ledgerService.post(
                contact,
                type,
                amount,
                "Confirmed WhatsApp entry for " + contact.getName() + " (" + type + ")",
                pending.getMessage(),
                pending,
                amountMatchesParsed,
                "CONFIRMATION"
        );

        pending.setStatus(ConfirmationStatus.CONFIRMED);
        pending.setConfirmedAmount(amount);
        pending.setResolvedAt(Instant.now());
        pending.setResolutionNote(truncate(request.note(), 2000));
        pending.setResultingEntry(entry);
        confirmationRepository.save(pending);

        pending.getMessage().setStatus(MessageStatus.POSTED);
        pending.getMessage().setContact(contact);
        pending.getMessage().setProcessedAt(Instant.now());
        pending.getMessage().setReplyText("Entry #" + entry.getId() + " posted: "
                + type + " ₹" + amount.setScale(2, RoundingMode.HALF_UP)
                + " for " + contact.getName() + ".");
        return new ResolveConfirmationResponse(
                pending.getId(),
                pending.getStatus().name(),
                entry.getId(),
                ledgerService.balance(contact.getId()),
                amountMatchesParsed,
                "Ledger entry posted"
        );
    }

    private ResolveConfirmationResponse cancel(PendingConfirmation pending, String note) {
        pending.setStatus(ConfirmationStatus.CANCELLED);
        pending.setResolvedAt(Instant.now());
        pending.setResolutionNote(truncate(note, 2000));
        confirmationRepository.save(pending);

        pending.getMessage().setStatus(MessageStatus.CANCELLED);
        pending.getMessage().setProcessedAt(Instant.now());
        pending.getMessage().setReplyText("Entry cancelled.");

        Long contactId = pending.getContact() == null ? null : pending.getContact().getId();
        return new ResolveConfirmationResponse(
                pending.getId(),
                pending.getStatus().name(),
                null,
                contactId == null ? null : ledgerService.balance(contactId),
                false,
                "Confirmation cancelled"
        );
    }

    private void validateCandidate(PendingConfirmation pending, Contact contact) {
        Set<Long> candidateIds = candidateIds(pending.getCandidateContacts());
        if (!candidateIds.isEmpty() && !candidateIds.contains(contact.getId())) {
            throw ApiException.badRequest("Selected contact is not one of the confirmation candidates");
        }
    }

    private Set<Long> candidateIds(String value) {
        if (value == null || value.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(value.split("\\|"))
                .map(part -> part.contains(":") ? part.substring(0, part.indexOf(':')) : part)
                .map(String::trim)
                .filter(part -> !part.isEmpty())
                .map(Long::parseLong)
                .collect(Collectors.toSet());
    }

    private PendingConfirmation find(Long confirmationId) {
        return confirmationRepository.findById(confirmationId)
                .orElseThrow(() -> ApiException.notFound("Confirmation not found: " + confirmationId));
    }

    public PendingConfirmationResponse toResponse(PendingConfirmation pending) {
        return new PendingConfirmationResponse(
                pending.getId(),
                pending.getMessage() == null ? null : pending.getMessage().getId(),
                pending.getStatus().name(),
                pending.getReason().name(),
                pending.getIntentType() == null ? null : pending.getIntentType().name(),
                pending.getParsedAmount(),
                pending.getConfirmedAmount(),
                pending.getAmountCandidates(),
                pending.getParsedContactName(),
                pending.getCandidateContacts(),
                pending.getAmbiguityCodes(),
                pending.getQuestion(),
                pending.getCreatedAt(),
                pending.getResolvedAt(),
                pending.getResultingEntry() == null ? null : pending.getResultingEntry().getId(),
                pending.getResolutionNote()
        );
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}

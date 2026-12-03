package com.munim.backend.service;

import com.munim.backend.domain.Contact;
import com.munim.backend.domain.InboundMessage;
import com.munim.backend.domain.IntentType;
import com.munim.backend.domain.LedgerEntry;
import com.munim.backend.domain.LedgerEntryType;
import com.munim.backend.domain.PendingConfirmation;
import com.munim.backend.exception.ApiException;
import com.munim.backend.repository.LedgerEntryRepository;
import com.munim.backend.web.dto.LedgerEntryResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class LedgerService {

    private final LedgerEntryRepository ledgerEntryRepository;

    public LedgerService(LedgerEntryRepository ledgerEntryRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Transactional
    public LedgerEntry post(
            Contact contact,
            IntentType intentType,
            BigDecimal amount,
            String description,
            InboundMessage sourceMessage,
            PendingConfirmation confirmation,
            boolean amountMatchesParsed,
            String createdBy
    ) {
        if (contact == null) {
            throw ApiException.badRequest("Contact is required");
        }
        if (intentType == null || intentType == IntentType.UNKNOWN) {
            throw ApiException.badRequest("A confirmed CHARGE or PAYMENT intent is required");
        }
        if (amount == null || amount.signum() <= 0) {
            throw ApiException.badRequest("Amount must be greater than zero");
        }

        BigDecimal normalizedAmount = amount.setScale(2, RoundingMode.HALF_UP);
        LedgerEntry entry = new LedgerEntry();
        entry.setContact(contact);
        entry.setType(intentType == IntentType.CHARGE
                ? LedgerEntryType.CHARGE
                : LedgerEntryType.PAYMENT);
        entry.setAmount(normalizedAmount);
        entry.setSignedAmount(intentType == IntentType.CHARGE
                ? normalizedAmount
                : normalizedAmount.negate());
        entry.setDescription(truncate(description, 2000));
        entry.setSourceMessage(sourceMessage);
        entry.setConfirmation(confirmation);
        entry.setAmountMatchesParsed(amountMatchesParsed);
        entry.setCreatedBy(createdBy == null ? "UNKNOWN" : truncate(createdBy, 50));
        return ledgerEntryRepository.save(entry);
    }

    @Transactional
    public LedgerEntry reverse(Long ledgerEntryId, String reason) {
        LedgerEntry original = ledgerEntryRepository.findById(ledgerEntryId)
                .orElseThrow(() -> ApiException.notFound("Ledger entry not found: " + ledgerEntryId));

        if (original.getType() == LedgerEntryType.REVERSAL) {
            throw ApiException.conflict("A reversal entry cannot be reversed again");
        }
        if (original.isReversed() || ledgerEntryRepository.existsByReversalOfId(original.getId())) {
            throw ApiException.conflict("Ledger entry is already reversed");
        }

        original.setReversed(true);
        ledgerEntryRepository.save(original);

        LedgerEntry reversal = new LedgerEntry();
        reversal.setContact(original.getContact());
        reversal.setType(LedgerEntryType.REVERSAL);
        reversal.setAmount(original.getAmount());
        reversal.setSignedAmount(original.getSignedAmount().negate());
        reversal.setCurrency(original.getCurrency());
        reversal.setDescription(truncate(
                "Reversal of ledger entry #" + original.getId()
                        + (reason == null || reason.isBlank() ? "" : ": " + reason),
                2000
        ));
        reversal.setReversalOf(original);
        reversal.setAmountMatchesParsed(original.isAmountMatchesParsed());
        reversal.setCreatedBy("REVERSAL");
        return ledgerEntryRepository.save(reversal);
    }

    @Transactional(readOnly = true)
    public BigDecimal balance(Long contactId) {
        BigDecimal balance = ledgerEntryRepository.sumSignedAmountByContactId(contactId);
        return balance == null ? BigDecimal.ZERO.setScale(2) : balance.setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> ledgerForContact(Long contactId) {
        return ledgerEntryRepository.findByContactIdOrderByCreatedAtDescIdDesc(contactId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public LedgerEntryResponse getEntry(Long ledgerEntryId) {
        LedgerEntry entry = ledgerEntryRepository.findById(ledgerEntryId)
                .orElseThrow(() -> ApiException.notFound("Ledger entry not found: " + ledgerEntryId));
        return toResponse(entry);
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> entriesForMessage(Long messageId) {
        return ledgerEntryRepository.findBySourceMessageIdOrderByCreatedAtAsc(messageId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public LedgerEntryResponse toResponse(LedgerEntry entry) {
        Long reversedBy = ledgerEntryRepository.findByReversalOfId(entry.getId())
                .map(LedgerEntry::getId)
                .orElse(null);
        return new LedgerEntryResponse(
                entry.getId(),
                entry.getContact() == null ? null : entry.getContact().getId(),
                entry.getContact() == null ? null : entry.getContact().getName(),
                entry.getType().name(),
                entry.getAmount(),
                entry.getSignedAmount(),
                entry.getCurrency(),
                entry.getDescription(),
                entry.isReversed(),
                entry.getReversalOf() == null ? null : entry.getReversalOf().getId(),
                reversedBy,
                entry.getSourceMessage() == null ? null : entry.getSourceMessage().getId(),
                entry.getConfirmation() == null ? null : entry.getConfirmation().getId(),
                entry.isAmountMatchesParsed(),
                entry.getCreatedBy(),
                entry.getCreatedAt()
        );
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}

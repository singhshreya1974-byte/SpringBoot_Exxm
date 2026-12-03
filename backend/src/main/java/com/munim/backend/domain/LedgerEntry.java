package com.munim.backend.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contact_id", nullable = false)
    private Contact contact;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private LedgerEntryType type;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal signedAmount;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(length = 2000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_message_id")
    private InboundMessage sourceMessage;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "confirmation_id")
    private PendingConfirmation confirmation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reversal_of_id", unique = true)
    private LedgerEntry reversalOf;

    @Column(nullable = false)
    private boolean reversed;

    @Column(nullable = false)
    private boolean amountMatchesParsed = true;

    @Column(nullable = false, length = 50)
    private String createdBy;

    @Column(nullable = false)
    private Instant createdAt;

    public LedgerEntry() {
    }

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Contact getContact() {
        return contact;
    }

    public void setContact(Contact contact) {
        this.contact = contact;
    }

    public LedgerEntryType getType() {
        return type;
    }

    public void setType(LedgerEntryType type) {
        this.type = type;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public BigDecimal getSignedAmount() {
        return signedAmount;
    }

    public void setSignedAmount(BigDecimal signedAmount) {
        this.signedAmount = signedAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public InboundMessage getSourceMessage() {
        return sourceMessage;
    }

    public void setSourceMessage(InboundMessage sourceMessage) {
        this.sourceMessage = sourceMessage;
    }

    public PendingConfirmation getConfirmation() {
        return confirmation;
    }

    public void setConfirmation(PendingConfirmation confirmation) {
        this.confirmation = confirmation;
    }

    public LedgerEntry getReversalOf() {
        return reversalOf;
    }

    public void setReversalOf(LedgerEntry reversalOf) {
        this.reversalOf = reversalOf;
    }

    public boolean isReversed() {
        return reversed;
    }

    public void setReversed(boolean reversed) {
        this.reversed = reversed;
    }

    public boolean isAmountMatchesParsed() {
        return amountMatchesParsed;
    }

    public void setAmountMatchesParsed(boolean amountMatchesParsed) {
        this.amountMatchesParsed = amountMatchesParsed;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}

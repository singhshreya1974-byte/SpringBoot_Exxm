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
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "pending_confirmations")
public class PendingConfirmation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "message_id", nullable = false, unique = true)
    private InboundMessage message;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contact_id")
    private Contact contact;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private IntentType intentType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ConfirmationReason reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ConfirmationStatus status = ConfirmationStatus.PENDING;

    @Column(precision = 19, scale = 2)
    private BigDecimal parsedAmount;

    @Column(precision = 19, scale = 2)
    private BigDecimal confirmedAmount;

    @Column(length = 500)
    private String amountCandidates;

    @Column(length = 500)
    private String parsedContactName;

    @Column(length = 4000)
    private String candidateContacts;

    @Column(length = 500)
    private String ambiguityCodes;

    @Column(length = 2000)
    private String question;

    @Column(length = 2000)
    private String resolutionNote;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant resolvedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resulting_entry_id")
    private LedgerEntry resultingEntry;

    @Version
    private long version;

    public PendingConfirmation() {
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

    public InboundMessage getMessage() {
        return message;
    }

    public void setMessage(InboundMessage message) {
        this.message = message;
    }

    public Contact getContact() {
        return contact;
    }

    public void setContact(Contact contact) {
        this.contact = contact;
    }

    public IntentType getIntentType() {
        return intentType;
    }

    public void setIntentType(IntentType intentType) {
        this.intentType = intentType;
    }

    public ConfirmationReason getReason() {
        return reason;
    }

    public void setReason(ConfirmationReason reason) {
        this.reason = reason;
    }

    public ConfirmationStatus getStatus() {
        return status;
    }

    public void setStatus(ConfirmationStatus status) {
        this.status = status;
    }

    public BigDecimal getParsedAmount() {
        return parsedAmount;
    }

    public void setParsedAmount(BigDecimal parsedAmount) {
        this.parsedAmount = parsedAmount;
    }

    public BigDecimal getConfirmedAmount() {
        return confirmedAmount;
    }

    public void setConfirmedAmount(BigDecimal confirmedAmount) {
        this.confirmedAmount = confirmedAmount;
    }

    public String getAmountCandidates() {
        return amountCandidates;
    }

    public void setAmountCandidates(String amountCandidates) {
        this.amountCandidates = amountCandidates;
    }

    public String getParsedContactName() {
        return parsedContactName;
    }

    public void setParsedContactName(String parsedContactName) {
        this.parsedContactName = parsedContactName;
    }

    public String getCandidateContacts() {
        return candidateContacts;
    }

    public void setCandidateContacts(String candidateContacts) {
        this.candidateContacts = candidateContacts;
    }

    public String getAmbiguityCodes() {
        return ambiguityCodes;
    }

    public void setAmbiguityCodes(String ambiguityCodes) {
        this.ambiguityCodes = ambiguityCodes;
    }

    public String getQuestion() {
        return question;
    }

    public void setQuestion(String question) {
        this.question = question;
    }

    public String getResolutionNote() {
        return resolutionNote;
    }

    public void setResolutionNote(String resolutionNote) {
        this.resolutionNote = resolutionNote;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(Instant resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public LedgerEntry getResultingEntry() {
        return resultingEntry;
    }

    public void setResultingEntry(LedgerEntry resultingEntry) {
        this.resultingEntry = resultingEntry;
    }

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }
}

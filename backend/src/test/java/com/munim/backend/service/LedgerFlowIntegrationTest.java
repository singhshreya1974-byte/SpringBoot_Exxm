package com.munim.backend.service;

import com.munim.backend.domain.ConfirmationStatus;
import com.munim.backend.domain.Contact;
import com.munim.backend.domain.LedgerEntry;
import com.munim.backend.domain.LedgerEntryType;
import com.munim.backend.domain.MessageStatus;
import com.munim.backend.domain.PendingConfirmation;
import com.munim.backend.exception.ApiException;
import com.munim.backend.repository.ContactRepository;
import com.munim.backend.repository.InboundMessageRepository;
import com.munim.backend.repository.LedgerEntryRepository;
import com.munim.backend.repository.PendingConfirmationRepository;
import com.munim.backend.web.dto.LedgerEntryResponse;
import com.munim.backend.web.dto.ResolveConfirmationRequest;
import com.munim.backend.web.dto.ResolveConfirmationResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class LedgerFlowIntegrationTest {

    private static final String SENDER = "919900000001";

    @Autowired
    private WhatsAppIngestService ingestService;

    @Autowired
    private ConfirmationService confirmationService;

    @Autowired
    private LedgerService ledgerService;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private InboundMessageRepository messageRepository;

    @Autowired
    private PendingConfirmationRepository confirmationRepository;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("update pending_confirmations set resulting_entry_id = null");
        jdbcTemplate.execute("delete from ledger_entries where reversal_of_id is not null");
        jdbcTemplate.execute("delete from ledger_entries");
        jdbcTemplate.execute("delete from pending_confirmations");
        jdbcTemplate.execute("delete from transcripts");
        jdbcTemplate.execute("delete from inbound_messages");
        jdbcTemplate.execute("delete from contacts");
    }

    @Test
    void duplicateMessageCreatesOnlyOneLedgerEntry() {
        Contact ramesh = contact("Ramesh Kumar", "919876543210", "ramesh,ramesh kumar");

        IngestOutcome first = ingest("dup-1", "Ramesh Kumar ko 500 udhar diya");
        IngestOutcome second = ingest("dup-1", "Ramesh Kumar ko 500 udhar diya");

        assertThat(first.status()).isEqualTo(MessageStatus.POSTED.name());
        assertThat(first.ledgerEntryId()).isNotNull();
        assertThat(second.duplicate()).isTrue();
        assertThat(second.messageId()).isEqualTo(first.messageId());
        assertThat(ledgerEntryRepository.countByContactId(ramesh.getId())).isEqualTo(1);
        assertThat(messageRepository.findByProviderAndProviderMessageId("whatsapp", "dup-1")
                .orElseThrow()
                .getDuplicateCount()).isEqualTo(1);
    }

    @Test
    void ambiguousAmountWaitsForConfirmationBeforePosting() {
        Contact ramesh = contact("Ramesh Kumar", "919876543210", "ramesh,ramesh kumar");

        IngestOutcome outcome = ingest("amb-amount-1", "Ramesh Kumar ko 500 ya 600 udhar diya");

        assertThat(outcome.status()).isEqualTo(MessageStatus.NEEDS_CONFIRMATION.name());
        assertThat(outcome.pendingConfirmationId()).isNotNull();
        assertThat(outcome.ledgerEntryId()).isNull();
        assertThat(ledgerEntryRepository.countByContactId(ramesh.getId())).isZero();

        PendingConfirmation pending = confirmationRepository.findById(outcome.pendingConfirmationId())
                .orElseThrow();
        assertThat(pending.getStatus()).isEqualTo(ConfirmationStatus.PENDING);
        assertThat(pending.getReason().name()).isEqualTo("AMBIGUOUS_AMOUNT");

        ResolveConfirmationResponse resolved = confirmationService.resolve(
                pending.getId(),
                new ResolveConfirmationRequest("CONFIRM", null, new BigDecimal("500.00"), null, "demo")
        );

        assertThat(resolved.status()).isEqualTo(ConfirmationStatus.CONFIRMED.name());
        assertThat(resolved.ledgerEntryId()).isNotNull();
        assertThat(resolved.balance()).isEqualByComparingTo("500.00");
        assertThat(ledgerEntryRepository.countByContactId(ramesh.getId())).isEqualTo(1);
    }

    @Test
    void ambiguousContactNeedsExplicitChoice() {
        Contact kumar = contact("Ramesh Kumar", "919876543210", "ramesh");
        Contact gupta = contact("Ramesh Gupta", "919876543211", "ramesh");

        IngestOutcome outcome = ingest("amb-contact-1", "Ramesh ko 500 udhar");

        assertThat(outcome.status()).isEqualTo(MessageStatus.NEEDS_CONFIRMATION.name());
        PendingConfirmation pending = confirmationRepository.findById(outcome.pendingConfirmationId())
                .orElseThrow();
        assertThat(pending.getReason().name()).isEqualTo("AMBIGUOUS_CONTACT");

        ResolveConfirmationResponse resolved = confirmationService.resolve(
                pending.getId(),
                new ResolveConfirmationRequest("CONFIRM", gupta.getId(), null, null, "chose Gupta")
        );

        assertThat(resolved.status()).isEqualTo(ConfirmationStatus.CONFIRMED.name());
        assertThat(ledgerService.balance(kumar.getId())).isEqualByComparingTo("0.00");
        assertThat(ledgerService.balance(gupta.getId())).isEqualByComparingTo("500.00");
        assertThat(messageRepository.findById(outcome.messageId()).orElseThrow().getContact().getId())
                .isEqualTo(gupta.getId());
    }

    @Test
    void reversalCreatesCompensatingEntryAndLeavesAuditTrail() {
        Contact sharma = contact("Sharma Ji", "919876543212", "sharma,suresh sharma");

        IngestOutcome outcome = ingest("reverse-1", "Sharma Ji ko 1000 udhar diya");
        Long originalId = outcome.ledgerEntryId();
        assertThat(ledgerService.balance(sharma.getId())).isEqualByComparingTo("1000.00");

        LedgerEntry reversal = ledgerService.reverse(originalId, "wrong customer");
        LedgerEntryResponse original = ledgerService.getEntry(originalId);
        LedgerEntryResponse reversalResponse = ledgerService.getEntry(reversal.getId());

        assertThat(ledgerService.balance(sharma.getId())).isEqualByComparingTo("0.00");
        assertThat(original.reversed()).isTrue();
        assertThat(original.reversedByEntryId()).isEqualTo(reversal.getId());
        assertThat(reversalResponse.type()).isEqualTo(LedgerEntryType.REVERSAL.name());
        assertThat(reversalResponse.reversalOfEntryId()).isEqualTo(originalId);
        assertThat(reversalResponse.signedAmount()).isEqualByComparingTo("-1000.00");
        assertThat(ledgerEntryRepository.countByContactId(sharma.getId())).isEqualTo(2);
    }

    @Test
    void highValueEntryNeedsConfirmation() {
        Contact priya = contact("Priya Devi", "919876543213", "priya,priya devi");

        IngestOutcome outcome = ingest("high-value-1", "Priya Devi ko 15000 udhar diya");

        assertThat(outcome.status()).isEqualTo(MessageStatus.NEEDS_CONFIRMATION.name());
        PendingConfirmation pending = confirmationRepository.findById(outcome.pendingConfirmationId())
                .orElseThrow();
        assertThat(pending.getReason().name()).isEqualTo("HIGH_VALUE");

        ResolveConfirmationResponse resolved = confirmationService.resolve(
                pending.getId(),
                new ResolveConfirmationRequest("CONFIRM", null, null, null, "approved")
        );

        assertThat(resolved.status()).isEqualTo(ConfirmationStatus.CONFIRMED.name());
        assertThat(ledgerService.balance(priya.getId())).isEqualByComparingTo("15000.00");
    }

    @Test
    void unknownSenderIsRejectedByAllowlist() {
        assertThatThrownBy(() -> ingestService.ingest(new IngestCommand(
                "blocked-1",
                "919900000099",
                "text",
                "Ramesh Kumar ko 500 udhar diya",
                null,
                "{}"
        )))
                .isInstanceOf(ApiException.class)
                .satisfies(exception -> assertThat(((ApiException) exception).getStatus().value()).isEqualTo(403));
    }

    private Contact contact(String name, String phone, String aliases) {
        return contactRepository.save(new Contact(name, phone, aliases));
    }

    private IngestOutcome ingest(String messageId, String text) {
        return ingestService.ingest(new IngestCommand(
                messageId,
                SENDER,
                "text",
                text,
                null,
                "{\"messageId\":\"" + messageId + "\"}"
        ));
    }
}

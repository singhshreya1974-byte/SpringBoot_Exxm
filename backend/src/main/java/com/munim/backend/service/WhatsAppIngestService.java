package com.munim.backend.service;

import com.munim.backend.domain.ConfirmationReason;
import com.munim.backend.domain.Contact;
import com.munim.backend.domain.InboundMessage;
import com.munim.backend.domain.IntentType;
import com.munim.backend.domain.LedgerEntry;
import com.munim.backend.domain.MessageStatus;
import com.munim.backend.domain.PendingConfirmation;
import com.munim.backend.domain.Transcript;
import com.munim.backend.domain.TranscriptSource;
import com.munim.backend.exception.ApiException;
import com.munim.backend.parser.IntentParser;
import com.munim.backend.parser.ParsedIntent;
import com.munim.backend.parser.TextNormalizer;
import com.munim.backend.repository.ContactRepository;
import com.munim.backend.repository.InboundMessageRepository;
import com.munim.backend.repository.LedgerEntryRepository;
import com.munim.backend.repository.PendingConfirmationRepository;
import com.munim.backend.repository.TranscriptRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class WhatsAppIngestService {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppIngestService.class);

    private final InboundMessageRepository messageRepository;
    private final TranscriptRepository transcriptRepository;
    private final PendingConfirmationRepository confirmationRepository;
    private final ContactRepository contactRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final IntentParser intentParser;
    private final TranscriptionService transcriptionService;
    private final LedgerService ledgerService;
    private final Set<String> allowedSenders;
    private final BigDecimal confirmationThreshold;

    public WhatsAppIngestService(
            InboundMessageRepository messageRepository,
            TranscriptRepository transcriptRepository,
            PendingConfirmationRepository confirmationRepository,
            ContactRepository contactRepository,
            LedgerEntryRepository ledgerEntryRepository,
            IntentParser intentParser,
            TranscriptionService transcriptionService,
            LedgerService ledgerService,
            @Value("${app.whatsapp.allowed-senders:}") String allowedSenders,
            @Value("${app.ledger.confirmation-threshold:10000}") String confirmationThreshold
    ) {
        this.messageRepository = messageRepository;
        this.transcriptRepository = transcriptRepository;
        this.confirmationRepository = confirmationRepository;
        this.contactRepository = contactRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.intentParser = intentParser;
        this.transcriptionService = transcriptionService;
        this.ledgerService = ledgerService;
        this.allowedSenders = parseAllowedSenders(allowedSenders);
        this.confirmationThreshold = new BigDecimal(confirmationThreshold);
    }

    @Transactional
    public IngestOutcome ingest(IngestCommand command) {
        String messageId = trimToNull(command.messageId());
        String sender = TextNormalizer.normalizePhone(command.from());
        String type = command.type() == null ? "text" : command.type().trim().toLowerCase(Locale.ROOT);

        if (messageId == null) {
            throw ApiException.badRequest("messageId is required");
        }
        if (sender.isBlank()) {
            throw ApiException.badRequest("Sender phone is required");
        }
        ensureAllowed(sender);

        InboundMessage existing = messageRepository
                .findByProviderAndProviderMessageId("whatsapp", messageId)
                .orElse(null);
        if (existing != null) {
            existing.setDuplicateCount(existing.getDuplicateCount() + 1);
            existing.setLastDuplicateAt(Instant.now());
            messageRepository.save(existing);
            log.info("Duplicate WhatsApp message ignored: {}", messageId);
            return outcomeFor(existing, true);
        }

        InboundMessage message = new InboundMessage();
        message.setProvider("whatsapp");
        message.setProviderMessageId(messageId);
        message.setSenderPhone(sender);
        message.setMessageType(type);
        message.setTextBody(truncate(command.text(), 10000));
        message.setMediaReference(truncate(command.mediaReference(), 2000));
        message.setRawPayload(truncate(command.rawPayload(), 100000));
        message.setStatus(MessageStatus.RECEIVED);
        message = messageRepository.save(message);

        TranscriptionResult transcription;
        try {
            transcription = transcribe(type, command.text(), command.mediaReference());
        } catch (RuntimeException exception) {
            log.warn("Transcription failed for {}: {}", messageId, exception.getMessage());
            return fail(message, "Transcription failed: " + exception.getMessage());
        }

        Transcript transcript = new Transcript();
        transcript.setMessage(message);
        transcript.setText(transcription.text());
        transcript.setSource(transcription.source());
        transcript.setConfidence(transcription.confidence());
        transcriptRepository.save(transcript);

        List<Contact> contacts = contactRepository.findByActiveTrueOrderByNameAsc();
        ParsedIntent parsed = intentParser.parse(transcription.text(), contacts);

        List<ConfirmationReason> issues = confirmationIssues(parsed);
        if (!issues.isEmpty()) {
            return createPendingConfirmation(message, parsed, issues, contacts);
        }

        Contact contact = contactRepository.findById(parsed.selectedContactId())
                .orElseThrow(() -> ApiException.notFound("Parsed contact no longer exists"));

        LedgerEntry entry = ledgerService.post(
                contact,
                parsed.type(),
                parsed.amount(),
                descriptionFor(parsed, transcription.text()),
                message,
                null,
                true,
                "WEBHOOK"
        );

        message.setStatus(MessageStatus.POSTED);
        message.setContact(contact);
        message.setProcessedAt(Instant.now());
        message.setReplyText("Entry #" + entry.getId() + " posted: "
                + parsed.type() + " ₹" + money(parsed.amount())
                + " for " + contact.getName() + ".");
        messageRepository.save(message);

        return new IngestOutcome(
                message.getId(),
                message.getProviderMessageId(),
                message.getStatus().name(),
                false,
                contact.getId(),
                null,
                entry.getId(),
                message.getReplyText(),
                null
        );
    }

    private TranscriptionResult transcribe(String type, String fixtureText, String mediaReference) {
        if ("text".equals(type)) {
            if (fixtureText == null || fixtureText.isBlank()) {
                throw new IllegalArgumentException("text message body is empty");
            }
            return new TranscriptionResult(fixtureText.trim(), TranscriptSource.TEXT, 1.0);
        }
        if ("audio".equals(type)) {
            if (fixtureText != null && !fixtureText.isBlank()) {
                return new TranscriptionResult(fixtureText.trim(), TranscriptSource.FIXTURE, 0.95);
            }
            if (mediaReference == null || mediaReference.isBlank()) {
                throw new IllegalArgumentException("audio message has no media reference or fixture text");
            }
            return transcriptionService.transcribe(mediaReference);
        }
        throw new IllegalArgumentException("unsupported message type: " + type);
    }

    private IngestOutcome createPendingConfirmation(
            InboundMessage message,
            ParsedIntent parsed,
            List<ConfirmationReason> issues,
            List<Contact> contacts
    ) {
        Contact selected = null;
        if (parsed.selectedContactId() != null) {
            selected = contactRepository.findById(parsed.selectedContactId()).orElse(null);
        }

        PendingConfirmation pending = new PendingConfirmation();
        pending.setMessage(message);
        pending.setContact(selected);
        pending.setIntentType(parsed.type());
        pending.setReason(issues.get(0));
        pending.setParsedAmount(parsed.amount());
        pending.setAmountCandidates(joinAmounts(parsed.amountCandidates()));
        pending.setParsedContactName(parsed.contactName());
        pending.setCandidateContacts(candidateContacts(parsed, contacts));
        pending.setAmbiguityCodes(issues.stream().map(Enum::name).reduce((a, b) -> a + "," + b).orElse(""));
        pending.setQuestion(questionFor(parsed, issues, contacts));
        pending = confirmationRepository.save(pending);

        pending.setQuestion(pending.getQuestion() + " Confirmation ID: #" + pending.getId());
        confirmationRepository.save(pending);

        message.setStatus(MessageStatus.NEEDS_CONFIRMATION);
        message.setContact(selected);
        message.setProcessedAt(Instant.now());
        message.setReplyText(pending.getQuestion());
        messageRepository.save(message);

        return new IngestOutcome(
                message.getId(),
                message.getProviderMessageId(),
                message.getStatus().name(),
                false,
                selected == null ? null : selected.getId(),
                pending.getId(),
                null,
                message.getReplyText(),
                null
        );
    }

    private IngestOutcome fail(InboundMessage message, String reason) {
        message.setStatus(MessageStatus.FAILED);
        message.setFailureReason(truncate(reason, 2000));
        message.setProcessedAt(Instant.now());
        messageRepository.save(message);
        return new IngestOutcome(
                message.getId(),
                message.getProviderMessageId(),
                message.getStatus().name(),
                false,
                null,
                null,
                null,
                null,
                message.getFailureReason()
        );
    }

    private IngestOutcome outcomeFor(InboundMessage message, boolean duplicate) {
        PendingConfirmation pending = confirmationRepository.findByMessageId(message.getId()).orElse(null);
        Long ledgerId = ledgerEntryRepository.findBySourceMessageIdOrderByCreatedAtAsc(message.getId())
                .stream()
                .findFirst()
                .map(LedgerEntry::getId)
                .orElse(null);
        return new IngestOutcome(
                message.getId(),
                message.getProviderMessageId(),
                message.getStatus().name(),
                duplicate,
                message.getContact() == null ? null : message.getContact().getId(),
                pending == null ? null : pending.getId(),
                ledgerId,
                message.getReplyText(),
                message.getFailureReason()
        );
    }

    private List<ConfirmationReason> confirmationIssues(ParsedIntent parsed) {
        List<ConfirmationReason> issues = new ArrayList<>();
        if (parsed.amount() == null) {
            issues.add(parsed.amountCandidates().size() > 1
                    ? ConfirmationReason.AMBIGUOUS_AMOUNT
                    : ConfirmationReason.MISSING_AMOUNT);
        }
        if (parsed.type() == IntentType.UNKNOWN) {
            issues.add(ConfirmationReason.UNKNOWN_INTENT);
        }
        if (parsed.candidates().isEmpty()) {
            issues.add(ConfirmationReason.MISSING_CONTACT);
        } else if (parsed.selectedContactId() == null) {
            issues.add(ConfirmationReason.AMBIGUOUS_CONTACT);
        }
        if (parsed.amount() != null && parsed.amount().compareTo(confirmationThreshold) > 0) {
            issues.add(ConfirmationReason.HIGH_VALUE);
        }
        return issues;
    }

    private String questionFor(ParsedIntent parsed, List<ConfirmationReason> issues, List<Contact> contacts) {
        StringBuilder question = new StringBuilder();
        if (issues.contains(ConfirmationReason.AMBIGUOUS_AMOUNT)) {
            question.append("Amount clear nahi hai. Options: ")
                    .append(joinAmounts(parsed.amountCandidates()))
                    .append(". Confirm amount bhejein. ");
        } else if (issues.contains(ConfirmationReason.MISSING_AMOUNT)) {
            question.append("Amount nahi mila. Confirm amount bhejein. ");
        }
        if (issues.contains(ConfirmationReason.UNKNOWN_INTENT)) {
            question.append("Yeh udhar (CHARGE) hai ya jama (PAYMENT)? Type confirm karein. ");
        }
        if (issues.contains(ConfirmationReason.MISSING_CONTACT)) {
            question.append("Contact identify nahi hua. Existing contact choose karein. ");
        } else if (issues.contains(ConfirmationReason.AMBIGUOUS_CONTACT)) {
            question.append("Kaun sa contact? ");
            if (!parsed.candidates().isEmpty()) {
                question.append(parsed.candidates().stream()
                        .limit(5)
                        .map(candidate -> candidate.name() + " (#" + candidate.id() + ")")
                        .reduce((a, b) -> a + ", " + b)
                        .orElse(""));
                question.append(". ");
            }
        }
        if (issues.contains(ConfirmationReason.HIGH_VALUE)) {
            question.append("₹").append(money(parsed.amount())).append(" bada amount hai. Confirm karein. ");
        }
        if (question.isEmpty()) {
            question.append("Please confirm this entry. ");
        }
        return question.toString().trim();
    }

    private String candidateContacts(ParsedIntent parsed, List<Contact> contacts) {
        List<String> values = new ArrayList<>();
        if (!parsed.candidates().isEmpty()) {
            parsed.candidates().stream().limit(10).forEach(candidate ->
                    values.add(candidate.id() + ":" + candidate.name()));
        } else {
            contacts.stream().limit(10).forEach(contact ->
                    values.add(contact.getId() + ":" + contact.getName()));
        }
        return truncate(String.join("|", values), 4000);
    }

    private String descriptionFor(ParsedIntent parsed, String transcript) {
        String prefix = parsed.type() == IntentType.CHARGE ? "Udhar/credit" : "Payment received";
        return truncate(prefix + ": " + transcript, 2000);
    }

    private String joinAmounts(List<BigDecimal> amounts) {
        return amounts.stream()
                .map(this::money)
                .reduce((a, b) -> a + ", " + b)
                .orElse("");
    }

    private String money(BigDecimal amount) {
        return amount == null ? "0.00" : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private void ensureAllowed(String sender) {
        if (!allowedSenders.isEmpty() && !allowedSenders.contains(sender)) {
            throw ApiException.forbidden("Sender is not allowlisted: " + sender);
        }
    }

    private Set<String> parseAllowedSenders(String value) {
        if (value == null || value.isBlank()) {
            return Set.of();
        }
        Set<String> result = new LinkedHashSet<>();
        Arrays.stream(value.split(","))
                .map(TextNormalizer::normalizePhone)
                .filter(phone -> !phone.isBlank())
                .forEach(result::add);
        return Set.copyOf(result);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}

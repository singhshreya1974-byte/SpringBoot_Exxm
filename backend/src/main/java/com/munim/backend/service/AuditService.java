package com.munim.backend.service;

import com.munim.backend.domain.InboundMessage;
import com.munim.backend.domain.MessageStatus;
import com.munim.backend.domain.PendingConfirmation;
import com.munim.backend.domain.Transcript;
import com.munim.backend.exception.ApiException;
import com.munim.backend.repository.InboundMessageRepository;
import com.munim.backend.repository.PendingConfirmationRepository;
import com.munim.backend.repository.TranscriptRepository;
import com.munim.backend.web.dto.AuditMessageResponse;
import com.munim.backend.web.dto.PageResponse;
import com.munim.backend.web.dto.PendingConfirmationResponse;
import com.munim.backend.web.dto.TranscriptResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuditService {

    private final InboundMessageRepository messageRepository;
    private final TranscriptRepository transcriptRepository;
    private final PendingConfirmationRepository confirmationRepository;
    private final ConfirmationService confirmationService;
    private final LedgerService ledgerService;

    public AuditService(
            InboundMessageRepository messageRepository,
            TranscriptRepository transcriptRepository,
            PendingConfirmationRepository confirmationRepository,
            ConfirmationService confirmationService,
            LedgerService ledgerService
    ) {
        this.messageRepository = messageRepository;
        this.transcriptRepository = transcriptRepository;
        this.confirmationRepository = confirmationRepository;
        this.confirmationService = confirmationService;
        this.ledgerService = ledgerService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditMessageResponse> list(
            Long contactId,
            MessageStatus status,
            int page,
            int size
    ) {
        Page<InboundMessage> messages = messageRepository.findAudit(
                contactId,
                status,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100))
        );
        Page<AuditMessageResponse> mapped = messages.map(message -> map(message, false));
        return PageResponse.from(mapped);
    }

    @Transactional(readOnly = true)
    public AuditMessageResponse detail(Long messageId) {
        InboundMessage message = messageRepository.findById(messageId)
                .orElseThrow(() -> ApiException.notFound("Inbound message not found: " + messageId));
        return map(message, true);
    }

    @Transactional(readOnly = true)
    public List<AuditMessageResponse> recent(int limit) {
        return messageRepository.findTop5ByOrderByReceivedAtDesc()
                .stream()
                .limit(Math.max(0, limit))
                .map(message -> map(message, false))
                .toList();
    }

    private AuditMessageResponse map(InboundMessage message, boolean includeRawPayload) {
        Transcript transcript = transcriptRepository.findByMessageId(message.getId()).orElse(null);
        PendingConfirmation pending = confirmationRepository.findByMessageId(message.getId()).orElse(null);
        PendingConfirmationResponse confirmation = pending == null
                ? null
                : confirmationService.toResponse(pending);

        TranscriptResponse transcriptResponse = transcript == null ? null : new TranscriptResponse(
                transcript.getId(),
                transcript.getText(),
                transcript.getSource().name(),
                transcript.getConfidence(),
                transcript.getCreatedAt()
        );

        return new AuditMessageResponse(
                message.getId(),
                message.getProvider(),
                message.getProviderMessageId(),
                message.getSenderPhone(),
                message.getMessageType(),
                message.getStatus().name(),
                message.getTextBody(),
                message.getReplyText(),
                message.getFailureReason(),
                message.getDuplicateCount(),
                message.getReceivedAt(),
                message.getProcessedAt(),
                message.getContact() == null ? null : message.getContact().getId(),
                message.getContact() == null ? null : message.getContact().getName(),
                transcriptResponse,
                confirmation,
                ledgerService.entriesForMessage(message.getId()),
                includeRawPayload ? message.getRawPayload() : null
        );
    }
}

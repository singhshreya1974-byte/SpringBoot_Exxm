package com.munim.backend.service;

import com.munim.backend.domain.ConfirmationStatus;
import com.munim.backend.repository.PendingConfirmationRepository;
import com.munim.backend.web.dto.ContactResponse;
import com.munim.backend.web.dto.DashboardResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class DashboardService {

    private final ContactService contactService;
    private final AuditService auditService;
    private final PendingConfirmationRepository confirmationRepository;

    public DashboardService(
            ContactService contactService,
            AuditService auditService,
            PendingConfirmationRepository confirmationRepository
    ) {
        this.contactService = contactService;
        this.auditService = auditService;
        this.confirmationRepository = confirmationRepository;
    }

    @Transactional(readOnly = true)
    public DashboardResponse dashboard() {
        List<ContactResponse> contacts = contactService.listContacts();

        BigDecimal receivable = contacts.stream()
                .map(ContactResponse::balance)
                .filter(balance -> balance.signum() > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal advance = contacts.stream()
                .map(ContactResponse::balance)
                .filter(balance -> balance.signum() < 0)
                .map(BigDecimal::abs)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new DashboardResponse(
                receivable.setScale(2, RoundingMode.HALF_UP),
                advance.setScale(2, RoundingMode.HALF_UP),
                contacts.size(),
                confirmationRepository.countByStatus(ConfirmationStatus.PENDING),
                contacts,
                auditService.recent(5)
        );
    }
}

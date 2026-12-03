package com.munim.backend.repository;

import com.munim.backend.domain.ConfirmationStatus;
import com.munim.backend.domain.PendingConfirmation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PendingConfirmationRepository extends JpaRepository<PendingConfirmation, Long> {

    Optional<PendingConfirmation> findByMessageId(Long messageId);

    List<PendingConfirmation> findByStatusOrderByCreatedAtDescIdDesc(ConfirmationStatus status);

    long countByStatus(ConfirmationStatus status);
}

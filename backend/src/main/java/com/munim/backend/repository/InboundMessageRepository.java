package com.munim.backend.repository;

import com.munim.backend.domain.InboundMessage;
import com.munim.backend.domain.MessageStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InboundMessageRepository extends JpaRepository<InboundMessage, Long> {

    Optional<InboundMessage> findByProviderAndProviderMessageId(String provider, String providerMessageId);

    @Query("""
            select m from InboundMessage m
            where (:contactId is null or m.contact.id = :contactId)
              and (:status is null or m.status = :status)
            order by m.receivedAt desc, m.id desc
            """)
    Page<InboundMessage> findAudit(
            @Param("contactId") Long contactId,
            @Param("status") MessageStatus status,
            Pageable pageable
    );

    List<InboundMessage> findTop5ByOrderByReceivedAtDesc();
}

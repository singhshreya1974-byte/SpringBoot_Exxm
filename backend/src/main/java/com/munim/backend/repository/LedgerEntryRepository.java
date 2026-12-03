package com.munim.backend.repository;

import com.munim.backend.domain.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    @Query("select sum(e.signedAmount) from LedgerEntry e where e.contact.id = :contactId")
    BigDecimal sumSignedAmountByContactId(@Param("contactId") Long contactId);

    List<LedgerEntry> findByContactIdOrderByCreatedAtDescIdDesc(Long contactId);

    List<LedgerEntry> findBySourceMessageIdOrderByCreatedAtAsc(Long messageId);

    Optional<LedgerEntry> findByReversalOfId(Long reversalOfId);

    boolean existsByReversalOfId(Long reversalOfId);

    long countByContactId(Long contactId);
}

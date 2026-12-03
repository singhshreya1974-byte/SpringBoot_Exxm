package com.munim.backend.repository;

import com.munim.backend.domain.Transcript;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TranscriptRepository extends JpaRepository<Transcript, Long> {

    Optional<Transcript> findByMessageId(Long messageId);
}

package com.munim.backend.parser;

import java.util.List;

public record ContactMatchResult(
        List<ContactCandidate> candidates,
        Long selectedContactId
) {
}

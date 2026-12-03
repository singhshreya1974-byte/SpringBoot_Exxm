package com.munim.backend.parser;

import com.munim.backend.domain.Contact;
import com.munim.backend.domain.IntentType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RuleBasedIntentParserTest {

    private final RuleBasedIntentParser parser = new RuleBasedIntentParser(new ContactMatcher());

    @Test
    void parsesHinglishChargeWithFullName() {
        Contact ramesh = contact(1L, "Ramesh Kumar", "ramesh,ramesh kumar");
        Contact gupta = contact(2L, "Ramesh Gupta", "ramesh,ramesh gupta");

        ParsedIntent parsed = parser.parse("Ramesh Kumar ko 500 udhar diya", List.of(ramesh, gupta));

        assertThat(parsed.type()).isEqualTo(IntentType.CHARGE);
        assertThat(parsed.amount()).isEqualByComparingTo(new BigDecimal("500.00"));
        assertThat(parsed.selectedContactId()).isEqualTo(1L);
        assertThat(parsed.ambiguities()).isEmpty();
    }

    @Test
    void parsesPaymentLanguage() {
        Contact ramesh = contact(1L, "Ramesh Kumar", "ramesh,ramesh kumar");

        ParsedIntent parsed = parser.parse("Ramesh Kumar ne 500 jama kiye", List.of(ramesh));

        assertThat(parsed.type()).isEqualTo(IntentType.PAYMENT);
        assertThat(parsed.amount()).isEqualByComparingTo(new BigDecimal("500.00"));
        assertThat(parsed.selectedContactId()).isEqualTo(1L);
    }

    @Test
    void flagsMultipleAmounts() {
        Contact ramesh = contact(1L, "Ramesh Kumar", "ramesh,ramesh kumar");

        ParsedIntent parsed = parser.parse("Ramesh Kumar ko 500 ya 600 udhar diya", List.of(ramesh));

        assertThat(parsed.amount()).isNull();
        assertThat(parsed.amountCandidates()).containsExactly(
                new BigDecimal("500.00"),
                new BigDecimal("600.00")
        );
        assertThat(parsed.ambiguities()).contains("MULTIPLE_AMOUNTS");
    }

    @Test
    void flagsAmbiguousFirstName() {
        Contact kumar = contact(1L, "Ramesh Kumar", "ramesh");
        Contact gupta = contact(2L, "Ramesh Gupta", "ramesh");

        ParsedIntent parsed = parser.parse("Ramesh ko 500 udhar", List.of(kumar, gupta));

        assertThat(parsed.selectedContactId()).isNull();
        assertThat(parsed.candidates()).hasSize(2);
        assertThat(parsed.ambiguities()).contains("AMBIGUOUS_CONTACT");
    }

    @Test
    void fullNameBreaksAmbiguity() {
        Contact kumar = contact(1L, "Ramesh Kumar", "ramesh");
        Contact gupta = contact(2L, "Ramesh Gupta", "ramesh");

        ParsedIntent parsed = parser.parse("Ramesh Gupta ko 500 udhar", List.of(kumar, gupta));

        assertThat(parsed.selectedContactId()).isEqualTo(2L);
        assertThat(parsed.ambiguities()).doesNotContain("AMBIGUOUS_CONTACT");
    }

    private Contact contact(Long id, String name, String aliases) {
        Contact contact = new Contact(name, "91990000000" + id, aliases);
        contact.setId(id);
        return contact;
    }
}

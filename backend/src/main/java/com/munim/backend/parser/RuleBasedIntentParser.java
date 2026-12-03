package com.munim.backend.parser;

import com.munim.backend.domain.Contact;
import com.munim.backend.domain.IntentType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class RuleBasedIntentParser implements IntentParser {

    private static final Pattern AMOUNT_PATTERN = Pattern.compile(
            "(?<![a-z0-9])(?:₹|rs\\.?|inr|rupees?|rupaye?|rupay|रुपये|रु\\.?)?\\s*"
                    + "(\\d{1,3}(?:,\\d{3})*(?:\\.\\d{1,2})?|\\d+(?:\\.\\d{1,2})?)(?![a-z0-9])",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern NE_WORD = Pattern.compile("(^|\\s)ne(\\s|$)");
    private static final Pattern KO_WORD = Pattern.compile("(^|\\s)ko(\\s|$)");

    private final ContactMatcher contactMatcher;

    public RuleBasedIntentParser(ContactMatcher contactMatcher) {
        this.contactMatcher = contactMatcher;
    }

    @Override
    public ParsedIntent parse(String text, List<Contact> contacts) {
        String normalized = TextNormalizer.normalize(text);
        AmountResult amountResult = extractAmount(normalized);
        IntentType type = detectType(normalized);
        ContactMatchResult contactMatch = contactMatcher.match(normalized, contacts);

        List<String> ambiguities = new ArrayList<>();
        if (amountResult.amount() == null) {
            ambiguities.add(amountResult.candidates().size() > 1
                    ? "MULTIPLE_AMOUNTS"
                    : "MISSING_AMOUNT");
        }
        if (type == IntentType.UNKNOWN) {
            ambiguities.add("UNKNOWN_INTENT");
        }
        if (contactMatch.candidates().isEmpty()) {
            ambiguities.add("MISSING_CONTACT");
        } else if (contactMatch.selectedContactId() == null) {
            ambiguities.add("AMBIGUOUS_CONTACT");
        }

        double confidence = 1.0;
        for (String ignored : ambiguities) {
            confidence -= 0.25;
        }
        confidence = Math.max(0.05, confidence);

        String contactName = null;
        if (contactMatch.selectedContactId() != null) {
            for (ContactCandidate candidate : contactMatch.candidates()) {
                if (candidate.id().equals(contactMatch.selectedContactId())) {
                    contactName = candidate.name();
                    break;
                }
            }
        }

        return new ParsedIntent(
                type,
                amountResult.amount(),
                amountResult.raw(),
                amountResult.candidates(),
                contactName,
                contactMatch.candidates(),
                contactMatch.selectedContactId(),
                List.copyOf(ambiguities),
                confidence,
                normalized
        );
    }

    private AmountResult extractAmount(String normalized) {
        Matcher matcher = AMOUNT_PATTERN.matcher(normalized);
        List<AmountCandidate> candidates = new ArrayList<>();

        while (matcher.find()) {
            String raw = matcher.group(1);
            String digits = raw.replace(",", "");
            if (digits.replace(".", "").length() >= 10) {
                continue;
            }
            try {
                BigDecimal value = new BigDecimal(digits);
                if (value.signum() <= 0) {
                    continue;
                }
                String wholeMatch = matcher.group().trim();
                boolean currencyMarked = !wholeMatch.isEmpty()
                        && !Character.isDigit(wholeMatch.charAt(0));
                candidates.add(new AmountCandidate(value, raw, currencyMarked, matcher.start()));
            } catch (NumberFormatException ignored) {
                // Ignore malformed numbers rather than failing the whole message.
            }
        }

        if (candidates.isEmpty()) {
            return new AmountResult(null, null, List.of());
        }

        List<BigDecimal> distinct = distinctValues(candidates);
        if (distinct.size() == 1) {
            return new AmountResult(
                    normalizeMoney(distinct.get(0)),
                    candidates.get(0).raw(),
                    List.of(normalizeMoney(distinct.get(0)))
            );
        }

        List<AmountCandidate> marked = candidates.stream()
                .filter(AmountCandidate::currencyMarked)
                .toList();
        List<BigDecimal> markedDistinct = distinctValues(marked);
        if (markedDistinct.size() == 1) {
            return new AmountResult(
                    normalizeMoney(markedDistinct.get(0)),
                    marked.get(0).raw(),
                    distinct.stream().map(this::normalizeMoney).toList()
            );
        }

        String raw = candidates.stream()
                .map(AmountCandidate::raw)
                .reduce((left, right) -> left + ", " + right)
                .orElse(null);
        return new AmountResult(
                null,
                raw,
                distinct.stream().map(this::normalizeMoney).toList()
        );
    }

    private List<BigDecimal> distinctValues(List<AmountCandidate> candidates) {
        List<BigDecimal> values = new ArrayList<>();
        for (AmountCandidate candidate : candidates) {
            boolean exists = values.stream()
                    .anyMatch(value -> value.compareTo(candidate.value()) == 0);
            if (!exists) {
                values.add(candidate.value());
            }
        }
        return values;
    }

    private IntentType detectType(String normalized) {
        boolean charge = TextNormalizer.containsAny(
                normalized,
                "udhar", "udhaar", "credit", "baki", "baaki", "due",
                "उधार", "बाकी"
        );
        boolean payment = TextNormalizer.containsAny(
                normalized,
                "jama", "jamaa", "paid", "payment", "mila", "mili",
                "received", "vasool", "जमा", "मिला", "मिली", "वसूल"
        );

        if (charge && !payment) {
            return IntentType.CHARGE;
        }
        if (payment && !charge) {
            return IntentType.PAYMENT;
        }
        if (!charge) {
            boolean hasNe = NE_WORD.matcher(normalized).find();
            boolean hasKo = KO_WORD.matcher(normalized).find();
            boolean hasDiya = TextNormalizer.containsAny(normalized, "diya", "diye");
            if (hasNe && hasDiya) {
                return IntentType.PAYMENT;
            }
            if (hasKo && hasDiya) {
                return IntentType.CHARGE;
            }
        }
        return IntentType.UNKNOWN;
    }

    private BigDecimal normalizeMoney(BigDecimal value) {
        return value.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private record AmountCandidate(
            BigDecimal value,
            String raw,
            boolean currencyMarked,
            int index
    ) {
    }

    private record AmountResult(
            BigDecimal amount,
            String raw,
            List<BigDecimal> candidates
    ) {
    }
}

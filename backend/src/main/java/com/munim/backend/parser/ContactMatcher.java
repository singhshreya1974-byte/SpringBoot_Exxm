package com.munim.backend.parser;

import com.munim.backend.domain.Contact;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class ContactMatcher {

    public ContactMatchResult match(String text, List<Contact> contacts) {
        String normalized = TextNormalizer.normalizeForContact(text);
        Set<String> textTokens = tokens(normalized);
        Map<Long, ContactCandidate> scored = new LinkedHashMap<>();

        for (Contact contact : contacts) {
            if (contact.getId() == null) {
                continue;
            }

            String fullName = TextNormalizer.normalizeForContact(contact.getName());
            int score = 0;

            if (fullName.length() >= 3 && containsPhrase(normalized, fullName)) {
                score = Math.max(score, 200 + fullName.length());
            }

            for (String alias : contact.aliasList()) {
                String normalizedAlias = TextNormalizer.normalizeForContact(alias);
                if (normalizedAlias.length() >= 3 && containsPhrase(normalized, normalizedAlias)) {
                    score = Math.max(score, 100 + normalizedAlias.length());
                }
            }

            Set<String> contactTokens = tokens(fullName + " " + TextNormalizer.normalizeForContact(contact.getAliases()));
            int tokenScore = 0;
            for (String textToken : textTokens) {
                if (textToken.length() < 3) {
                    continue;
                }
                for (String contactToken : contactTokens) {
                    if (contactToken.length() < 3) {
                        continue;
                    }
                    if (contactToken.equals(textToken)) {
                        tokenScore += 10;
                        break;
                    }
                    if (contactToken.length() > 4
                            && textToken.length() > 4
                            && TextNormalizer.levenshtein(contactToken, textToken) <= 1) {
                        tokenScore += 5;
                        break;
                    }
                }
            }
            score += tokenScore;

            if (score > 0) {
                scored.put(contact.getId(), new ContactCandidate(
                        contact.getId(),
                        contact.getName(),
                        contact.getPhone(),
                        score
                ));
            }
        }

        List<ContactCandidate> candidates = new ArrayList<>(scored.values());
        candidates.sort(Comparator
                .comparingInt(ContactCandidate::score).reversed()
                .thenComparing(ContactCandidate::name));

        Long selected = null;
        if (candidates.size() == 1) {
            selected = candidates.get(0).id();
        } else if (candidates.size() > 1
                && candidates.get(0).score() > candidates.get(1).score()) {
            selected = candidates.get(0).id();
        }

        return new ContactMatchResult(List.copyOf(candidates), selected);
    }

    private Set<String> tokens(String value) {
        Set<String> result = new LinkedHashSet<>();
        if (value == null || value.isBlank()) {
            return result;
        }
        for (String token : value.split("\\s+")) {
            if (!token.isBlank()) {
                result.add(token);
            }
        }
        return result;
    }

    private boolean containsPhrase(String text, String phrase) {
        if (text == null || phrase == null || phrase.isBlank()) {
            return false;
        }
        return (" " + text + " ").contains(" " + phrase + " ");
    }
}

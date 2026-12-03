package com.munim.backend.parser;

import java.util.Locale;

public final class TextNormalizer {

    private static final char[] DEVANAGARI_DIGITS = {
            '०', '१', '२', '३', '४', '५', '६', '७', '८', '९'
    };

    private TextNormalizer() {
    }

    public static String normalize(String input) {
        if (input == null) {
            return "";
        }
        String value = input.toLowerCase(Locale.ROOT).trim();
        value = translateDevanagariDigits(value);
        value = value.replaceAll("[^\\p{L}\\p{N}\\s.,₹]", " ");
        return value.replaceAll("\\s+", " ").trim();
    }

    public static String normalizeForContact(String input) {
        String value = normalize(input);
        value = value.replaceAll("[^\\p{L}\\p{N}\\s]", " ");
        return value.replaceAll("\\s+", " ").trim();
    }

    public static String normalizePhone(String input) {
        if (input == null) {
            return "";
        }
        String digits = input.replaceAll("\\D", "");
        if (digits.startsWith("00")) {
            digits = digits.substring(2);
        }
        return digits;
    }

    public static boolean containsAny(String text, String... needles) {
        if (text == null || text.isBlank()) {
            return false;
        }
        for (String needle : needles) {
            if (text.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    public static int levenshtein(String left, String right) {
        int[] previous = new int[right.length() + 1];
        int[] current = new int[right.length() + 1];

        for (int j = 0; j <= right.length(); j++) {
            previous[j] = j;
        }

        for (int i = 1; i <= left.length(); i++) {
            current[0] = i;
            for (int j = 1; j <= right.length(); j++) {
                int cost = left.charAt(i - 1) == right.charAt(j - 1) ? 0 : 1;
                current[j] = Math.min(
                        Math.min(current[j - 1] + 1, previous[j] + 1),
                        previous[j - 1] + cost
                );
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }

        return previous[right.length()];
    }

    private static String translateDevanagariDigits(String value) {
        StringBuilder builder = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            int digit = indexOf(character);
            builder.append(digit >= 0 ? (char) ('0' + digit) : character);
        }
        return builder.toString();
    }

    private static int indexOf(char character) {
        for (int i = 0; i < DEVANAGARI_DIGITS.length; i++) {
            if (DEVANAGARI_DIGITS[i] == character) {
                return i;
            }
        }
        return -1;
    }
}

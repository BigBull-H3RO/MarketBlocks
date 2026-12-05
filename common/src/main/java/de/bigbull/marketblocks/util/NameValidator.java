package de.bigbull.marketblocks.util;

import java.util.regex.Pattern;

/**
 * Sanitizes player-editable shop, marketplace page, and NPC names.
 */
public class NameValidator {

    public static final int MAX_SHOP_NAME_LENGTH = 32;
    public static final int MAX_PAGE_NAME_LENGTH = 64;
    public static final int MAX_NPC_NAME_LENGTH = 32;

    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\u0000-\\u001F\\u007F]");
    private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("(?i)[§&]#[0-9A-F]{6}");
    private static final Pattern EXTENDED_HEX_PATTERN = Pattern.compile("(?i)[§&]x([§&][0-9A-F]){6}");
    private static final Pattern FORMATTING_PATTERN = Pattern.compile("(?i)[§&][0-9A-FK-OR]");

    public static String sanitizeName(String input) {
        return sanitizeWithLengthLimit(input, MAX_SHOP_NAME_LENGTH);
    }

    public static String sanitizePageName(String input) {
        return sanitizeWithLengthLimit(input, MAX_PAGE_NAME_LENGTH);
    }

    public static String sanitizeNpcName(String input) {
        return sanitizeWithLengthLimit(input, MAX_NPC_NAME_LENGTH);
    }

    private static String sanitizeWithLengthLimit(String input, int maxLength) {
        if (input == null) {
            return "";
        }

        // Remove delimiters and control chars before stripping formatting codes so split sequences like "§|k" cannot reform.
        String sanitized = CONTROL_CHARS.matcher(input).replaceAll("").replace("|", "");
        sanitized = stripColorCodes(sanitized).replace("§", "").trim();

        if (sanitized.length() > maxLength) {
            int end = maxLength;
            if (end > 0 && Character.isHighSurrogate(sanitized.charAt(end - 1))) {
                end--;
            }
            sanitized = sanitized.substring(0, end);
        }

        return sanitized;
    }

    private static String stripColorCodes(String input) {
        String current = input;
        while (true) {
            String next = HEX_COLOR_PATTERN.matcher(current).replaceAll("");
            next = EXTENDED_HEX_PATTERN.matcher(next).replaceAll("");
            next = FORMATTING_PATTERN.matcher(next).replaceAll("");
            if (next.equals(current)) {
                return next;
            }
            current = next;
        }
    }
}

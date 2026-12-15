package com.hotelbooking.domain.common;

/** Input and invariant checks. Every failure is a {@link ValidationException}, which the API answers with 400. */
public final class Guard {

    /** The longest text any one field accepts: names, cities, payment references, idempotency keys. */
    public static final int MAX_TEXT_LENGTH = 200;

    private Guard() {
    }

    public static void require(boolean condition, String message) {
        if (!condition) {
            throw new ValidationException(message);
        }
    }

    public static <T> T notNull(T value, String fieldName) {
        require(value != null, fieldName + " is required");
        return value;
    }

    public static String notBlank(String value, String fieldName) {
        require(value != null && !value.isBlank(), fieldName + " must not be blank");
        return plainText(value, fieldName);
    }

    /**
     * Strips the value and checks it is short, single-line text. Every value is kept in memory, and names are
     * logged, so a newline or escape code could forge a log line, and a direction override could disguise one.
     * Length counts code points, so a simple emoji counts once.
     */
    public static String plainText(String value, String fieldName) {
        String stripped = value.strip();
        require(stripped.codePointCount(0, stripped.length()) <= MAX_TEXT_LENGTH,
                fieldName + " must be at most " + MAX_TEXT_LENGTH + " characters");
        require(stripped.codePoints().allMatch(Guard::isSafeText),
                fieldName + " must not contain control characters, line breaks or direction overrides");
        return stripped;
    }

    /**
     * False for control codes, Unicode line and paragraph separators, half of a broken surrogate pair, and the
     * bidirectional overrides and isolates (U+202A–U+202E, U+2066–U+2069). Other invisible formatting characters,
     * such as the zero-width joiners that Indic scripts and emoji use, are allowed.
     */
    private static boolean isSafeText(int codePoint) {
        boolean directionOverride = (codePoint >= 0x202A && codePoint <= 0x202E) || (codePoint >= 0x2066 && codePoint <= 0x2069);
        return switch (Character.getType(codePoint)) {
            case Character.CONTROL, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR, Character.SURROGATE -> false;
            default -> !directionOverride;
        };
    }

    public static int positive(int value, String fieldName) {
        require(value > 0, fieldName + " must be greater than zero");
        return value;
    }
}

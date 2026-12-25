package com.example.examplemod;

import java.util.OptionalDouble;

public final class GlobeNumberInput {
    private GlobeNumberInput() {
    }

    // only digits and one dot, blocks -, +, e, etc.
    public static boolean isValidDraft(String text) {
        if (text.isEmpty())
            return true;
        boolean seenDot = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '0' && c <= '9')
                continue;
            if (c == '.' && !seenDot) {
                seenDot = true;
                continue;
            }
            return false;
        }
        return true;
    }

    public static OptionalDouble parsePositive(String text) {
        if (text == null || text.isBlank() || text.equals(".")) {
            return OptionalDouble.empty();
        }
        try {
            double val = Double.parseDouble(text);
            if (!Double.isFinite(val) || val < SnowGlobeSettings.MIN_DIMENSION_BLOCKS) {
                return OptionalDouble.empty();
            }
            return OptionalDouble.of(val);
        } catch (NumberFormatException ex) {
            return OptionalDouble.empty();
        }
    }
}
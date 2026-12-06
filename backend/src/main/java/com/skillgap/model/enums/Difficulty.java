package com.skillgap.model.enums;

import java.util.Locale;

public enum Difficulty {
    EASY("Beginner"),
    MEDIUM("Intermediate"),
    HARD("Advanced"),
    BEGINNER("Beginner"),
    INTERMEDIATE("Intermediate"),
    ADVANCED("Advanced");

    private final String displayLabel;

    Difficulty(String displayLabel) {
        this.displayLabel = displayLabel;
    }

    public String getDisplayLabel() {
        return displayLabel;
    }

    public static Difficulty parseFlexible(String raw) {
        if (raw == null || raw.isBlank()) {
            return INTERMEDIATE;
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        return switch (norm) {
            case "BEGINNER", "EASY" -> BEGINNER;
            case "INTERMEDIATE", "MEDIUM" -> INTERMEDIATE;
            case "ADVANCED", "HARD" -> ADVANCED;
            default -> throw new IllegalArgumentException("Unsupported difficulty level: " + raw);
        };
    }
}

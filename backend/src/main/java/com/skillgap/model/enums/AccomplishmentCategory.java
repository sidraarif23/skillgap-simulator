package com.skillgap.model.enums;

/**
 * Supported categories for user-entered and platform-verified timeline accomplishments.
 */
public enum AccomplishmentCategory {
    COMPLETED_COURSE("Completed Course"),
    CERTIFICATION("Certification"),
    HACKATHON_COMPETITION("Hackathon & Competition"),
    AWARD_ACHIEVEMENT("Award & Achievement"),
    INTERNSHIP_EXPERIENCE("Internship & Experience"),
    COMPLETED_PROJECT("Completed Project"),
    LEARNING_MILESTONE("Learning Milestone");

    private final String displayLabel;

    AccomplishmentCategory(String displayLabel) {
        this.displayLabel = displayLabel;
    }

    public String getDisplayLabel() {
        return displayLabel;
    }
}

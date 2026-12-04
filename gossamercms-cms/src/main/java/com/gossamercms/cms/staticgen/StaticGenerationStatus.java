package com.gossamercms.cms.staticgen;

public enum StaticGenerationStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    COMPLETED_WITH_ERRORS,
    FAILED,
    CANCELLED;

    public boolean isActive() {
        return this == QUEUED || this == RUNNING;
    }

    public static StaticGenerationStatus parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing generation status");
        }
        return StaticGenerationStatus.valueOf(value.trim());
    }
}

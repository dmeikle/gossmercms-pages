package com.gossamercms.cms.staticgen;

public enum StaticGenerationPageStatus {
    SUCCEEDED,
    FAILED;

    public static StaticGenerationPageStatus parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing page status");
        }
        return StaticGenerationPageStatus.valueOf(value.trim());
    }
}

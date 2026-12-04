package com.gossamercms.cms.staticgen;

import java.util.regex.Pattern;

public final class StaticGenerationPaths {
    public static final Pattern SLUG = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");

    private StaticGenerationPaths() {
    }

    public static boolean isHomepage(String slug) {
        if (slug == null) {
            return false;
        }
        String normalized = slug.trim();
        return normalized.equals("/") || normalized.equals("home");
    }

    public static String canonicalPath(String slug) {
        requireSlug(slug);
        return isHomepage(slug) ? "/" : "/" + slug.trim();
    }

    public static void requireSlug(String slug) {
        if (slug == null || slug.isBlank()) {
            throw new IllegalArgumentException("Missing page slug");
        }
        String normalized = slug.trim();
        if (normalized.contains("..")
                || normalized.contains("\\")
                || normalized.contains("/")
                || normalized.contains("%")
                || !SLUG.matcher(normalized).matches()) {
            if (!isHomepage(normalized)) {
                throw new IllegalArgumentException("Invalid page slug");
            }
        }
    }
}

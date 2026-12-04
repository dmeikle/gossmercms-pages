package com.gossamercms.cms.staticgen;

import com.gossamercms.mvc.exceptions.ApiException;
import com.gossamercms.mvc.exceptions.UnauthorizedStatusException;
import com.gossamercms.mvc.jwt.CurrentJwtUser;
import org.springframework.http.HttpStatus;

import java.util.Locale;
import java.util.Set;

public final class StaticGenerationAuthorization {
    private static final Set<String> ROLES = Set.of(
            "system-admin",
            "admin",
            "content-manager",
            "superadmin"
    );
    private static final Set<String> PERMISSIONS = Set.of(
            "content.publish",
            "content.update",
            "content.create"
    );

    private StaticGenerationAuthorization() {
    }

    public static void authorize(CurrentJwtUser user) {
        if (user == null || !user.isAuthenticated()) {
            throw new UnauthorizedStatusException();
        }
        if (!isAdministrator(user)) {
            throw new ApiException(
                    "FORBIDDEN",
                    "You do not have permission to generate static pages.",
                    HttpStatus.FORBIDDEN.value()
            );
        }
    }

    public static boolean isAdministrator(CurrentJwtUser user) {
        if (user == null) {
            return false;
        }
        if (matches(user.getRoles(), ROLES)) {
            return true;
        }
        return matches(user.getPermissions(), PERMISSIONS);
    }

    private static boolean matches(String[] values, Set<String> allowed) {
        if (values == null) {
            return false;
        }
        for (String value : values) {
            if (value != null && allowed.contains(value.trim().toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }
}

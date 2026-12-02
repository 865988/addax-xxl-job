package com.addax.executor.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static AuthenticatedUser currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        return null;
    }

    public static Integer currentUserId() {
        AuthenticatedUser user = currentUser();
        return user != null ? user.getId() : 1;
    }

    public static String currentUsername() {
        AuthenticatedUser user = currentUser();
        return user != null ? user.getUsername() : "system";
    }

    public static boolean isAdmin() {
        AuthenticatedUser user = currentUser();
        return user != null && "ROLE_ADMIN".equalsIgnoreCase(user.getRole());
    }
}

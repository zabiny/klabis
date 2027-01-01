package com.klabis.common.users.domain;

import com.klabis.common.users.Authority;

import java.util.Set;

/**
 * Null check for user authority sets. An empty set is valid: a user may hold no authorities.
 */
public final class AuthorityValidator {

    // Private constructor to prevent instantiation
    private AuthorityValidator() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    /**
     * @throws IllegalArgumentException if authorities are null
     */
    public static void validateAuthorityEnums(Set<Authority> authorities) {
        if (authorities == null) {
            throw new IllegalArgumentException("Authorities required");
        }
    }
}

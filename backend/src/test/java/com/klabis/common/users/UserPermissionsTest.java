package com.klabis.common.users;

import com.klabis.common.users.domain.AuthorityNotGrantableOverAllException;
import com.klabis.common.users.domain.UserPermissions;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for {@link UserPermissions} aggregate.
 * <p>
 * Tests business rules and invariants:
 * - Factory methods (create, empty)
 * - Authority management (replace, has)
 * - Immutability and idempotency
 * - Equality and hashCode
 */
class UserPermissionsTest {

    private static final UserId TEST_USER_ID = new UserId(UUID.randomUUID());

    @Test
    void shouldCreateUserPermissionsWithAuthorities() {
        // Given
        Set<Authority> authorities = Set.of(
                Authority.MEMBERS_READ,
                Authority.MEMBERS_MANAGE
        );

        // When
        UserPermissions permissions = UserPermissions.create(TEST_USER_ID, authorities);

        // Then
        assertThat(permissions.getUserId()).isEqualTo(TEST_USER_ID);
        assertThat(permissions.getDirectAuthorities()).containsExactlyInAnyOrder(
                Authority.MEMBERS_READ,
                Authority.MEMBERS_MANAGE
        );
    }

    @Test
    void shouldCreateUserPermissionsEmpty() {
        // When
        UserPermissions permissions = UserPermissions.empty(TEST_USER_ID);

        // Then
        assertThat(permissions.getUserId()).isEqualTo(TEST_USER_ID);
        assertThat(permissions.getDirectAuthorities()).isEmpty();
    }

    @Test
    void shouldFailToCreateWithNullUserId() {
        // Given
        Set<Authority> authorities = Set.of(Authority.MEMBERS_READ);

        // When/Then
        assertThatIllegalArgumentException()
                .isThrownBy(() -> UserPermissions.create(null, authorities))
                .withMessageContaining("UserId must not be null");
    }

    @Test
    void shouldFailToCreateWithNullAuthorities() {
        // When/Then
        assertThatIllegalArgumentException()
                .isThrownBy(() -> UserPermissions.create(TEST_USER_ID, null))
                .withMessageContaining("Direct authorities must not be null");
    }

    @Test
    void shouldCheckHasDirectAuthority() {
        // Given
        UserPermissions permissions = UserPermissions.create(
                TEST_USER_ID,
                Set.of(Authority.MEMBERS_READ, Authority.MEMBERS_MANAGE)
        );

        // When/Then
        assertThat(permissions.hasDirectAuthority(Authority.MEMBERS_READ)).isTrue();
        assertThat(permissions.hasDirectAuthority(Authority.MEMBERS_MANAGE)).isTrue();
        assertThat(permissions.hasDirectAuthority(Authority.MEMBERS_PERMISSIONS)).isFalse();
    }

    @Test
    void shouldReplaceAllAuthorities() {
        // Given
        UserPermissions permissions = UserPermissions.create(
                TEST_USER_ID,
                Set.of(Authority.MEMBERS_READ, Authority.MEMBERS_MANAGE)
        );

        // When
        Set<Authority> newAuthorities = Set.of(
                Authority.MEMBERS_MANAGE,
                Authority.MEMBERS_PERMISSIONS
        );
        permissions.replaceAuthorities(newAuthorities);

        // Then
        assertThat(permissions.getDirectAuthorities()).containsExactlyInAnyOrder(
                Authority.MEMBERS_MANAGE,
                Authority.MEMBERS_PERMISSIONS
        );
    }

    @Test
    void shouldReplaceWithEmptyAuthorities() {
        // Given
        UserPermissions permissions = UserPermissions.create(
                TEST_USER_ID,
                Set.of(Authority.MEMBERS_READ)
        );

        // When
        permissions.replaceAuthorities(Set.of());

        // Then
        assertThat(permissions.getDirectAuthorities()).isEmpty();
    }

    @Test
    void shouldFailToReplaceWithNullAuthorities() {
        // Given
        UserPermissions permissions = UserPermissions.empty(TEST_USER_ID);

        // When/Then
        assertThatIllegalArgumentException()
                .isThrownBy(() -> permissions.replaceAuthorities((Set<Authority>) null))
                .withMessageContaining("New authorities must not be null");
    }

    @Test
    void shouldReturnUnmodifiableAuthoritiesSet() {
        // Given
        UserPermissions permissions = UserPermissions.create(
                TEST_USER_ID,
                Set.of(Authority.MEMBERS_READ)
        );

        // When
        Set<Authority> authorities = permissions.getDirectAuthorities();

        // Then - modifying returned set should throw exception
        assertThatThrownBy(() -> authorities.add(Authority.MEMBERS_MANAGE))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldImplementEqualityBasedOnUserId() {
        // Given
        UserId sameUserId = TEST_USER_ID;
        UserId differentUserId = new UserId(UUID.randomUUID());

        UserPermissions permissions1 = UserPermissions.create(sameUserId, Set.of(Authority.MEMBERS_READ));
        UserPermissions permissions2 = UserPermissions.create(sameUserId, Set.of(Authority.MEMBERS_MANAGE));
        UserPermissions permissions3 = UserPermissions.create(differentUserId, Set.of(Authority.MEMBERS_READ));

        // Then
        assertThat(permissions1).isEqualTo(permissions2);
        assertThat(permissions1).isNotEqualTo(permissions3);
        assertThat(permissions1.hashCode()).isEqualTo(permissions2.hashCode());
    }

    @Test
    void shouldReturnOnlyManageableAuthorities() {
        // Given
        UserPermissions permissions = UserPermissions.create(
                TEST_USER_ID,
                Set.of(Authority.MEMBERS_MANAGE, Authority.MEMBERS_READ, Authority.EVENTS_READ, Authority.MEMBERS_PERMISSIONS)
        );

        // When
        Set<Authority> manageable = permissions.getManageableAuthorities();

        // Then
        assertThat(manageable)
                .containsExactlyInAnyOrder(Authority.MEMBERS_MANAGE, Authority.MEMBERS_PERMISSIONS)
                .doesNotContainAnyElementsOf(Authority.getStandardUserAuthorities());
    }

    @Test
    void shouldExcludeSystemAdministratorFromManageableAuthorities() {
        // SYSTEM_ADMINISTRATOR is an internal-only authority — it must never surface in the permissions
        // response or dialog, even when directly assigned (e.g. to the bootstrap admin).
        UserPermissions permissions = UserPermissions.create(
                TEST_USER_ID,
                Set.of(Authority.SYSTEM_ADMINISTRATOR, Authority.MEMBERS_MANAGE, Authority.MEMBERS_READ)
        );

        assertThat(permissions.getManageableAuthorities())
                .containsExactly(Authority.MEMBERS_MANAGE)
                .doesNotContain(Authority.SYSTEM_ADMINISTRATOR);
    }

    @Test
    void shouldReturnEmptyManageableAuthoritiesWhenOnlyStandardPresent() {
        // Given
        UserPermissions permissions = UserPermissions.create(
                TEST_USER_ID,
                Set.of(Authority.MEMBERS_READ, Authority.EVENTS_READ)
        );

        // When/Then
        assertThat(permissions.getManageableAuthorities()).isEmpty();
    }

    @Test
    void shouldRejectAuthorityNotGrantableOverAllOnEveryWritePath() {
        Set<Authority> authorities = Set.of(Authority.MEMBERS_READ, Authority.MEMBERS_EDIT_PROFILE);
        UserPermissions permissions = UserPermissions.empty(TEST_USER_ID);

        assertThatThrownBy(() -> UserPermissions.create(TEST_USER_ID, authorities))
                .isInstanceOf(AuthorityNotGrantableOverAllException.class)
                .hasMessageContaining("MEMBERS:EDIT_PROFILE")
                .hasMessageNotContaining("MEMBERS:READ");
        assertThatThrownBy(() -> permissions.replaceAuthorities(authorities))
                .isInstanceOf(AuthorityNotGrantableOverAllException.class)
                .hasMessageContaining("MEMBERS:EDIT_PROFILE")
                .hasMessageNotContaining("MEMBERS:READ");
        assertThat(permissions.getDirectAuthorities()).isEmpty();
    }

    @Test
    void shouldAcceptAllGrantableAuthoritiesOnEveryWritePath() {
        UserPermissions permissions = UserPermissions.create(TEST_USER_ID, Authority.grantableOverAll());
        permissions.replaceAuthorities(Authority.grantableOverAll());

        assertThat(permissions.getDirectAuthorities()).isEqualTo(Authority.grantableOverAll());
    }
}

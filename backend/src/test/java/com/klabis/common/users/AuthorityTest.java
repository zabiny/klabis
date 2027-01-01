package com.klabis.common.users;

import com.klabis.common.authorization.GrantForm;
import com.klabis.common.authorization.TargetType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Authority target type and grant forms")
class AuthorityTest {

    static Stream<Arguments> expectedMetadata() {
        return Stream.of(
                Arguments.of(Authority.MEMBERS_MANAGE, TargetType.MEMBER, EnumSet.of(GrantForm.ALL)),
                Arguments.of(Authority.MEMBERS_READ, TargetType.MEMBER, EnumSet.of(GrantForm.ALL)),
                Arguments.of(Authority.MEMBERS_PERMISSIONS, TargetType.MEMBER, EnumSet.of(GrantForm.ALL)),
                Arguments.of(Authority.MEMBERS_EDIT_PROFILE, TargetType.MEMBER, EnumSet.of(GrantForm.SPECIFIC)),
                Arguments.of(Authority.MEMBERS_VIEW_PROFILE, TargetType.MEMBER, EnumSet.of(GrantForm.SPECIFIC)),
                Arguments.of(Authority.MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE, TargetType.MEMBER, EnumSet.of(GrantForm.SPECIFIC)),
                Arguments.of(Authority.EVENTS_REGISTER_MEMBER, TargetType.MEMBER, EnumSet.of(GrantForm.ALL, GrantForm.SPECIFIC)),
                Arguments.of(Authority.EVENTS_EDIT, TargetType.EVENT, EnumSet.of(GrantForm.SPECIFIC)),
                Arguments.of(Authority.EVENTS_MANAGE_REGISTRATIONS, TargetType.EVENT, EnumSet.of(GrantForm.SPECIFIC)),
                Arguments.of(Authority.GROUPS_OWNER, TargetType.GROUP, EnumSet.of(GrantForm.SPECIFIC)),
                Arguments.of(Authority.GROUPS_INVITATIONS, TargetType.GROUP, EnumSet.of(GrantForm.SPECIFIC)),
                Arguments.of(Authority.TAGS_ASSIGN, TargetType.TAG, EnumSet.of(GrantForm.ALL, GrantForm.SPECIFIC)),
                Arguments.of(Authority.EVENTS_READ, TargetType.EVENT, EnumSet.of(GrantForm.ALL)),
                Arguments.of(Authority.EVENTS_MANAGE, TargetType.EVENT, EnumSet.of(GrantForm.ALL)),
                Arguments.of(Authority.CALENDAR_MANAGE, TargetType.NONE, EnumSet.of(GrantForm.ALL)),
                Arguments.of(Authority.GROUPS_TRAINING, TargetType.NONE, EnumSet.of(GrantForm.ALL)),
                Arguments.of(Authority.FINANCE_MANAGE, TargetType.NONE, EnumSet.of(GrantForm.ALL)),
                Arguments.of(Authority.FINANCE_VIEW, TargetType.MEMBER, EnumSet.of(GrantForm.SPECIFIC)),
                Arguments.of(Authority.NOTIFICATIONS_MANAGE_SETTINGS, TargetType.MEMBER, EnumSet.of(GrantForm.SPECIFIC)),
                Arguments.of(Authority.SYNC_MANAGE, TargetType.NONE, EnumSet.of(GrantForm.ALL)),
                Arguments.of(Authority.SYSTEM_ADMINISTRATOR, TargetType.NONE, EnumSet.of(GrantForm.ALL))
        );
    }

    @ParameterizedTest
    @MethodSource("expectedMetadata")
    @DisplayName("every constant declares target type and grant forms")
    void shouldDeclareTargetTypeAndGrantForms(Authority authority, TargetType targetType, EnumSet<GrantForm> forms) {
        assertThat(authority.getTargetType()).isEqualTo(targetType);
        assertThat(authority.getGrantForms()).isEqualTo(forms);
    }

    @Test
    @DisplayName("expected metadata covers every constant")
    void shouldCoverEveryConstant() {
        var covered = expectedMetadata().map(a -> (Authority) a.get()[0]).toList();

        assertThat(covered).containsExactlyInAnyOrder(Authority.values());
    }

    @Test
    @DisplayName("assignable authorities are those holdable over everything, without standard ones and SYSTEM_ADMINISTRATOR")
    void shouldDeriveAssignableAuthoritiesFromGrantForms() {
        var expected = EnumSet.noneOf(Authority.class);
        for (Authority authority : Authority.values()) {
            if (authority.getGrantForms().contains(GrantForm.ALL)) {
                expected.add(authority);
            }
        }
        expected.removeAll(Authority.getStandardUserAuthorities());
        expected.remove(Authority.SYSTEM_ADMINISTRATOR);

        assertThat(Authority.assignableAuthorities()).isEqualTo(expected);
    }

    @Test
    @DisplayName("authorities grantable over everything are exactly those holdable over everything")
    void shouldDeriveGrantableOverAllFromGrantForms() {
        for (Authority authority : Authority.values()) {
            assertThat(Authority.grantableOverAll().contains(authority))
                    .as(authority.getValue())
                    .isEqualTo(authority.getGrantForms().contains(GrantForm.ALL));
        }
    }

    @Test
    @DisplayName("authorities holdable over specific targets are profile editing, registering members and the coordinator authorities")
    void shouldHaveExpectedAuthoritiesHoldableOverTargets() {
        assertThat(Authority.holdableOverTargets()).containsExactlyInAnyOrder(
                Authority.MEMBERS_EDIT_PROFILE, Authority.MEMBERS_VIEW_PROFILE, Authority.EVENTS_EDIT,
                Authority.EVENTS_MANAGE_REGISTRATIONS,
                Authority.GROUPS_OWNER, Authority.GROUPS_INVITATIONS, Authority.FINANCE_VIEW,
                Authority.EVENTS_REGISTER_MEMBER,
                Authority.MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE, Authority.NOTIFICATIONS_MANAGE_SETTINGS,
                Authority.TAGS_ASSIGN);
    }

    @Test
    @DisplayName("notification settings management has the wire value NOTIFICATIONS:MANAGE_SETTINGS and is never assignable")
    void shouldExposeNotificationsManageSettingsAsSpecificOnlyAuthority() {
        assertThat(Authority.NOTIFICATIONS_MANAGE_SETTINGS.getValue()).isEqualTo("NOTIFICATIONS:MANAGE_SETTINGS");
        assertThat(Authority.fromString("NOTIFICATIONS:MANAGE_SETTINGS"))
                .isEqualTo(Authority.NOTIFICATIONS_MANAGE_SETTINGS);
        assertThat(Authority.holdableOverTargets()).contains(Authority.NOTIFICATIONS_MANAGE_SETTINGS);
        assertThat(Authority.grantableOverAll()).doesNotContain(Authority.NOTIFICATIONS_MANAGE_SETTINGS);
        assertThat(Authority.assignableAuthorities()).doesNotContain(Authority.NOTIFICATIONS_MANAGE_SETTINGS);
    }

    @Test
    @DisplayName("account viewing has the wire value FINANCE:VIEW and is held over specific members only")
    void shouldExposeFinanceViewAsMemberTargetedSpecificAuthority() {
        assertThat(Authority.FINANCE_VIEW.getValue()).isEqualTo("FINANCE:VIEW");
        assertThat(Authority.fromString("FINANCE:VIEW")).isEqualTo(Authority.FINANCE_VIEW);
        assertThat(Authority.FINANCE_VIEW.getTargetType()).isEqualTo(TargetType.MEMBER);
        assertThat(Authority.holdableOverTargets()).contains(Authority.FINANCE_VIEW);
        assertThat(Authority.grantableOverAll()).doesNotContain(Authority.FINANCE_VIEW);
        assertThat(Authority.assignableAuthorities()).doesNotContain(Authority.FINANCE_VIEW);
    }

    @Test
    @DisplayName("profile viewing has the wire value MEMBERS:VIEW_PROFILE and is held over specific members only")
    void shouldExposeViewProfileAsMemberTargetedSpecificAuthority() {
        assertThat(Authority.MEMBERS_VIEW_PROFILE.getValue()).isEqualTo("MEMBERS:VIEW_PROFILE");
        assertThat(Authority.fromString("MEMBERS:VIEW_PROFILE")).isEqualTo(Authority.MEMBERS_VIEW_PROFILE);
        assertThat(Authority.grantableOverAll()).doesNotContain(Authority.MEMBERS_VIEW_PROFILE);
        assertThat(Authority.assignableAuthorities()).doesNotContain(Authority.MEMBERS_VIEW_PROFILE);
    }

    @Test
    @DisplayName("fee type selection has the wire value MEMBERS:SELECT_MEMBERSHIP_FEE_TYPE and is held over specific members only")
    void shouldExposeSelectMembershipFeeTypeAsMemberTargetedSpecificAuthority() {
        assertThat(Authority.MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE.getValue()).isEqualTo("MEMBERS:SELECT_MEMBERSHIP_FEE_TYPE");
        assertThat(Authority.fromString("MEMBERS:SELECT_MEMBERSHIP_FEE_TYPE"))
                .isEqualTo(Authority.MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE);
        assertThat(Authority.grantableOverAll()).doesNotContain(Authority.MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE);
        assertThat(Authority.assignableAuthorities()).doesNotContain(Authority.MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE);
    }

    @Test
    @DisplayName("coordinator authorities are neither assignable nor grantable over everything")
    void shouldNotOfferCoordinatorAuthoritiesForDirectGrant() {
        assertThat(Authority.assignableAuthorities())
                .doesNotContain(Authority.EVENTS_EDIT, Authority.EVENTS_MANAGE_REGISTRATIONS);
        assertThat(Authority.grantableOverAll())
                .doesNotContain(Authority.EVENTS_EDIT, Authority.EVENTS_MANAGE_REGISTRATIONS);
    }

    @Test
    @DisplayName("group ownership is neither assignable nor grantable over everything")
    void shouldNotOfferGroupOwnershipForDirectGrant() {
        assertThat(Authority.assignableAuthorities())
                .doesNotContain(Authority.GROUPS_OWNER, Authority.GROUPS_INVITATIONS);
        assertThat(Authority.grantableOverAll())
                .doesNotContain(Authority.GROUPS_OWNER, Authority.GROUPS_INVITATIONS);
    }

    @Test
    @DisplayName("an unknown wire value is refused")
    void shouldRefuseUnknownValue() {
        assertThatThrownBy(() -> Authority.fromString("MEMBERS:UNKNOWN"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("MEMBERS:UNKNOWN");
    }

    @Test
    @DisplayName("profile editing has the wire value MEMBERS:EDIT_PROFILE")
    void shouldExposeProfileEditingWireValue() {
        assertThat(Authority.MEMBERS_EDIT_PROFILE.getValue()).isEqualTo("MEMBERS:EDIT_PROFILE");
        assertThat(Authority.fromString("MEMBERS:EDIT_PROFILE")).isEqualTo(Authority.MEMBERS_EDIT_PROFILE);
    }

    @Test
    @DisplayName("profile editing is neither assignable in the permissions dialog nor grantable over everything")
    void shouldNotOfferProfileEditingForDirectGrant() {
        assertThat(Authority.assignableAuthorities()).doesNotContain(Authority.MEMBERS_EDIT_PROFILE);
        assertThat(Authority.grantableOverAll()).doesNotContain(Authority.MEMBERS_EDIT_PROFILE);
    }

    @Test
    @DisplayName("authorities holdable over targets are those with the specific grant form")
    void shouldDeriveHoldableOverTargetsFromGrantForms() {
        for (Authority authority : Authority.holdableOverTargets()) {
            assertThat(authority.getGrantForms()).contains(GrantForm.SPECIFIC);
        }
    }

    @Test
    @DisplayName("registering members is both assignable over everything and holdable over targets")
    void shouldAllowRegisterMemberInBothGrantForms() {
        assertThat(Authority.assignableAuthorities()).contains(Authority.EVENTS_REGISTER_MEMBER);
        assertThat(Authority.holdableOverTargets()).contains(Authority.EVENTS_REGISTER_MEMBER);
    }

    @Test
    @DisplayName("every authority has a scope equal to its prefix")
    void shouldDeriveScopeFromPrefix() {
        for (Authority authority : Authority.values()) {
            assertThat(authority.scope()).isEqualTo(authority.getValue().substring(0, authority.getValue().indexOf(':')));
        }
    }

    @Test
    @DisplayName("known scopes are exactly the *_SCOPE constants")
    void shouldKnowScopesMatchingScopeConstants() {
        Set<String> constants = Arrays.stream(Authority.class.getFields())
                .filter(f -> Modifier.isStatic(f.getModifiers()) && f.getName().endsWith("_SCOPE"))
                .map(AuthorityTest::constantValue)
                .collect(Collectors.toSet());

        assertThat(Authority.knownScopes()).isEqualTo(constants);
        assertThat(Authority.knownScopes()).contains("TAGS", "NOTIFICATIONS");
    }

    private static String constantValue(Field field) {
        try {
            return (String) field.get(null);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}

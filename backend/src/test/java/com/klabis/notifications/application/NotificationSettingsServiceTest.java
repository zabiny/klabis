package com.klabis.notifications.application;

import com.klabis.common.SecurityContextAuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.NotificationDeviceTestDataBuilder;
import com.klabis.notifications.application.NotificationSettingsPort.MinorView;
import com.klabis.notifications.application.NotificationSettingsPort.PreferenceView;
import com.klabis.notifications.application.NotificationSettingsPort.SettingsView;
import com.klabis.notifications.domain.NotificationCategory;
import com.klabis.notifications.domain.NotificationDevice;
import com.klabis.notifications.domain.NotificationPreferences;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("NotificationSettingsService (real authorization evaluator)")
class NotificationSettingsServiceTest {

    private static final UUID PARENT = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001");
    private static final UUID CHILD_NOVAK = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000002");
    private static final UUID CHILD_ADAMEC = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000003");
    private static final UserId PARENT_USER = new UserId(PARENT);

    private final NotificationDevicesPort devicesPort = mock(NotificationDevicesPort.class);
    private final NotificationPreferencesPort preferencesPort = mock(NotificationPreferencesPort.class);
    private final Members members = mock(Members.class);

    private NotificationSettingsService service(VapidProperties vapid) {
        return new NotificationSettingsService(devicesPort, preferencesPort,
                vapid, SecurityContextAuthorizationEvaluator.create(), members);
    }

    private NotificationSettingsService service() {
        return service(new VapidProperties("BPublic", "private", "mailto:a@b.cz"));
    }

    private static List<PreferenceView> defaultRows() {
        return List.of(
                new PreferenceView(NotificationCategory.FINANCE, true, true),
                new PreferenceView(NotificationCategory.TRAINING_GROUPS, true, false),
                new PreferenceView(NotificationCategory.GROUPS, true, true),
                new PreferenceView(NotificationCategory.REGISTRATIONS, true, true),
                new PreferenceView(NotificationCategory.EVENT_COORDINATION, true, true));
    }

    private static List<PreferenceView> defaultRowsWithFinancePushOff() {
        List<PreferenceView> rows = new ArrayList<>(defaultRows());
        rows.set(0, new PreferenceView(NotificationCategory.FINANCE, false, true));
        return rows;
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(UUID self, boolean member, Set<UUID> manageable) {
        Set<TargetRef> targets = new HashSet<>();
        manageable.forEach(id -> targets.add(TargetRef.member(id)));
        JwtParams params = JwtParams.jwtTokenParams("user", new UserId(self));
        if (member) {
            params = params.withMemberId(new MemberId(self));
        }
        SecurityContextHolder.getContext().setAuthentication(KlabisAuthenticationFactory.createAuthenticationToken(
                params, TestSnapshots.of(Set.of(), Map.of(Authority.NOTIFICATIONS_MANAGE_SETTINGS, targets))));
    }

    private void emptyPreferences() {
        when(preferencesPort.preferencesOf(any())).thenAnswer(i -> NotificationPreferences.forUser(i.getArgument(0)));
    }

    private void knownMembers(Map<UUID, String[]> names, Set<UUID> minors) {
        Map<MemberId, MemberDto> byId = new LinkedHashMap<>();
        names.forEach((id, n) -> byId.put(new MemberId(id),
                MemberDtoBuilder.builder().memberId(id).firstName(n[0]).lastName(n[1]).build()));
        names.keySet().forEach(id -> when(members.isMinor(new MemberId(id))).thenReturn(minors.contains(id)));
        when(members.findByIds(any())).thenAnswer(i -> {
            java.util.Collection<MemberId> asked = i.getArgument(0);
            Map<MemberId, MemberDto> found = new LinkedHashMap<>();
            byId.forEach((k, v) -> {
                if (asked.contains(k)) {
                    found.put(k, v);
                }
            });
            return found;
        });
    }

    @Test
    @DisplayName("a user who may manage own settings is not managed by guardians, and sees own devices")
    void adultManagesOwnSettings() {
        authenticate(PARENT, false, Set.of(PARENT));
        emptyPreferences();
        NotificationDevice device = NotificationDeviceTestDataBuilder.aDevice().withOwner(PARENT_USER).build();
        when(devicesPort.listDevices(PARENT_USER)).thenReturn(List.of(device));

        SettingsView view = service().settingsOf(PARENT_USER);

        assertThat(view.managedByGuardians()).isFalse();
        assertThat(view.devices()).containsExactly(device);
        assertThat(view.minors()).isEmpty();
        verify(members, never()).findByIds(any());
    }

    @Test
    @DisplayName("a user without the grant over self (a minor) is managed by guardians")
    void minorIsManagedByGuardians() {
        authenticate(PARENT, true, Set.of());
        emptyPreferences();
        when(devicesPort.listDevices(PARENT_USER)).thenReturn(List.of());

        assertThat(service().settingsOf(PARENT_USER).managedByGuardians()).isTrue();
    }

    @Test
    @DisplayName("push is available and the VAPID public key published only when push is configured")
    void pushAvailability() {
        authenticate(PARENT, false, Set.of(PARENT));
        emptyPreferences();
        when(devicesPort.listDevices(PARENT_USER)).thenReturn(List.of());

        SettingsView configured = service().settingsOf(PARENT_USER);
        SettingsView unconfigured = service(new VapidProperties("", "", "mailto:a@b.cz"))
                .settingsOf(PARENT_USER);

        assertThat(configured.pushAvailable()).isTrue();
        assertThat(configured.vapidPublicKey()).isEqualTo("BPublic");
        assertThat(unconfigured.pushAvailable()).isFalse();
        assertThat(unconfigured.vapidPublicKey()).isNull();
    }

    @Test
    @DisplayName("preference rows list every category in display order, an override winning over the default")
    void effectivePreferencesPerCategory() {
        authenticate(PARENT, false, Set.of(PARENT));
        NotificationPreferences stored = NotificationPreferences.forUser(PARENT_USER);
        stored.apply(NotificationCategory.FINANCE, false, true);
        when(preferencesPort.preferencesOf(PARENT_USER)).thenReturn(stored);
        when(devicesPort.listDevices(PARENT_USER)).thenReturn(List.of());

        List<PreferenceView> rows = service().settingsOf(PARENT_USER).preferences();

        assertThat(rows).containsExactlyElementsOf(defaultRowsWithFinancePushOff());
        assertThat(rows).extracting(row -> row.category().label())
                .containsExactly("Finance", "Tréninkové skupiny", "Skupiny", "Přihlášky", "Vedoucí akce");
    }

    @Test
    @DisplayName("a guardian gets a section per managed minor, sorted by last then first name, without own id")
    void guardianSeesManagedMinors() {
        authenticate(PARENT, true, Set.of(PARENT, CHILD_NOVAK, CHILD_ADAMEC));
        emptyPreferences();
        when(devicesPort.listDevices(PARENT_USER)).thenReturn(List.of());
        knownMembers(Map.of(CHILD_NOVAK, new String[]{"Anna", "Novak"}, CHILD_ADAMEC, new String[]{"Bob", "Adamec"}),
                Set.of(CHILD_NOVAK, CHILD_ADAMEC));
        NotificationPreferences novakPrefs = NotificationPreferences.forUser(new UserId(CHILD_NOVAK));
        novakPrefs.apply(NotificationCategory.FINANCE, false, true);
        when(preferencesPort.preferencesOf(new UserId(CHILD_NOVAK))).thenReturn(novakPrefs);

        List<MinorView> minors = service().settingsOf(PARENT_USER).minors();

        assertThat(minors).extracting(MinorView::memberId).containsExactly(CHILD_ADAMEC, CHILD_NOVAK);
        assertThat(minors).extracting(MinorView::firstName).containsExactly("Bob", "Anna");
        assertThat(minors.get(1).preferences()).containsExactlyElementsOf(defaultRowsWithFinancePushOff());
        assertThat(minors.get(0).preferences()).containsExactlyElementsOf(defaultRows());
    }

    @Test
    @DisplayName("a managed member who turned 18 is not listed although the grant still exists")
    void adultChildIsNotListed() {
        authenticate(PARENT, true, Set.of(CHILD_NOVAK, CHILD_ADAMEC));
        emptyPreferences();
        when(devicesPort.listDevices(PARENT_USER)).thenReturn(List.of());
        knownMembers(Map.of(CHILD_NOVAK, new String[]{"Anna", "Novak"}, CHILD_ADAMEC, new String[]{"Bob", "Adamec"}),
                Set.of(CHILD_NOVAK));

        List<MinorView> minors = service().settingsOf(PARENT_USER).minors();

        assertThat(minors).extracting(MinorView::memberId).containsExactly(CHILD_NOVAK);
    }
}

package com.klabis.notifications.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationPreferences;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
class NotificationSettingsService implements NotificationSettingsPort {

    private final NotificationDevicesPort devicesPort;
    private final NotificationPreferencesPort preferencesPort;
    private final NotificationTypes types;
    private final VapidProperties vapidProperties;
    private final AuthorizationEvaluator authorizationEvaluator;
    private final Members members;

    NotificationSettingsService(NotificationDevicesPort devicesPort, NotificationPreferencesPort preferencesPort,
                                NotificationTypes types, VapidProperties vapidProperties,
                                AuthorizationEvaluator authorizationEvaluator, Members members) {
        this.devicesPort = devicesPort;
        this.preferencesPort = preferencesPort;
        this.types = types;
        this.vapidProperties = vapidProperties;
        this.authorizationEvaluator = authorizationEvaluator;
        this.members = members;
    }

    @Transactional(readOnly = true)
    @Override
    public SettingsView settingsOf(UserId user) {
        var devices = devicesPort.listDevices(user);
        boolean pushAvailable = vapidProperties.isConfigured();
        NotificationPreferences preferences = preferencesPort.preferencesOf(user);

        return new SettingsView(
                pushAvailable,
                pushAvailable ? vapidProperties.publicKey() : null,
                !authorizationEvaluator.has(Authority.NOTIFICATIONS_MANAGE_SETTINGS, TargetRef.member(user.uuid())),
                preferenceViews(preferences),
                devices,
                managedMinors(user));
    }

    private List<MinorView> managedMinors(UserId user) {
        Set<MemberId> managed = authorizationEvaluator
                .targetIdsOf(Authority.NOTIFICATIONS_MANAGE_SETTINGS, TargetType.MEMBER)
                .stream()
                .filter(id -> !id.equals(user.uuid()))
                .map(id -> MemberId.fromUserId(new UserId(id)))
                .filter(members::isMinor)
                .collect(Collectors.toSet());
        if (managed.isEmpty()) {
            return List.of();
        }
        return members.findByIds(managed).values().stream()
                .sorted(Comparator.comparing(MemberDto::lastName).thenComparing(MemberDto::firstName))
                .map(this::minorView)
                .toList();
    }

    private MinorView minorView(MemberDto member) {
        NotificationPreferences preferences = preferencesPort.preferencesOf(new UserId(member.memberId()));
        return new MinorView(member.memberId(), member.firstName(), member.lastName(), preferenceViews(preferences));
    }

    private List<PreferenceView> preferenceViews(NotificationPreferences preferences) {
        return types.all().stream()
                .map(handler -> new PreferenceView(handler.type(), handler.label(),
                        preferences.isEnabled(handler.type(), NotificationChannel.PUSH, handler.defaults()),
                        preferences.isEnabled(handler.type(), NotificationChannel.EMAIL, handler.defaults())))
                .toList();
    }
}

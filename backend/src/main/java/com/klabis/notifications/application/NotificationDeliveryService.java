package com.klabis.notifications.application;

import com.klabis.common.email.EmailMessage;
import com.klabis.common.email.EmailService;
import com.klabis.common.users.UserId;
import com.klabis.members.LegalGuardianContactDto;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationId;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.NotificationTypeHandler;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
class NotificationDeliveryService implements NotificationDeliveryPort {

    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryService.class);

    private final NotificationRepository notificationRepository;
    private final NotificationPreferencesRepository preferencesRepository;
    private final Map<NotificationType, NotificationTypeHandler<?>> handlers;
    private final Members members;
    private final LegalGuardians legalGuardians;
    private final NotificationRendering rendering;
    private final EmailService emailService;
    private final PushNotifications pushNotifications;
    private final NotificationDevicesPort devicesPort;
    private final String baseUrl;

    NotificationDeliveryService(NotificationRepository notificationRepository,
                                NotificationPreferencesRepository preferencesRepository,
                                List<NotificationTypeHandler<?>> handlers, Members members,
                                LegalGuardians legalGuardians, NotificationRendering rendering,
                                EmailService emailService, PushNotifications pushNotifications,
                                NotificationDevicesPort devicesPort, NotificationProperties properties) {
        this.notificationRepository = notificationRepository;
        this.preferencesRepository = preferencesRepository;
        this.handlers = handlers.stream().collect(Collectors.toUnmodifiableMap(NotificationTypeHandler::type,
                Function.identity()));
        this.members = members;
        this.legalGuardians = legalGuardians;
        this.rendering = rendering;
        this.emailService = emailService;
        this.pushNotifications = pushNotifications;
        this.devicesPort = devicesPort;
        this.baseUrl = properties.baseUrl();
    }

    @Override
    public void deliver(NotificationId notificationId, NotificationChannel channel) {
        Assert.isTrue(channel != NotificationChannel.FEED, "The feed is not a delivery channel");
        try {
            notificationRepository.findOne(NotificationFilter.all().withId(notificationId))
                    .filter(notification -> isDeliveredBy(notification, channel))
                    .ifPresent(notification -> {
                        if (channel == NotificationChannel.EMAIL) {
                            sendEmail(notification);
                        } else {
                            sendPush(notification);
                        }
                    });
        } catch (RuntimeException e) {
            log.error("{} delivery of notification {} failed", channel == NotificationChannel.EMAIL ? "E-mail" : "Push",
                    notificationId.value(), e);
        }
    }

    @Async
    @Override
    public void pushToDevicesOf(UserId recipient, PushMessage message) {
        pushToDevices(recipient, message);
    }

    private void sendEmail(Notification notification) {
        emailOf(notification).ifPresent(address -> {
            RenderedNotification rendered = rendering.render(notification, NotificationChannel.EMAIL, baseUrl);
            emailService.send(EmailMessage.html(address, rendered.title(), rendered.text()));
        });
    }

    private void sendPush(Notification notification) {
        if (notification.isForGuardian() && guardianContactOf(notification).isEmpty()) {
            return;
        }
        RenderedNotification rendered = rendering.render(notification, NotificationChannel.PUSH, "");
        pushToDevices(notification.getRecipient(),
                new PushMessage(rendered.title(), rendered.text(), rendered.targetPath()));
    }

    private void pushToDevices(UserId recipient, PushMessage message) {
        try {
            devicesPort.listDevices(recipient).forEach(device -> {
                if (pushNotifications.send(device, message) == PushResult.GONE) {
                    devicesPort.forgetEndpoint(device.getEndpoint());
                }
            });
        } catch (RuntimeException e) {
            log.warn("Push notification for user {} failed: {}", recipient, e.toString());
        }
    }

    private boolean isDeliveredBy(Notification notification, NotificationChannel channel) {
        if (isPushToMinor(notification, channel)) {
            return false;
        }
        NotificationTypeHandler<?> handler = handlers.get(notification.getType());
        if (handler == null) {
            log.warn("Notification {} of type '{}' has no registered handler, delivery skipped",
                    notification.getId().value(), notification.getType().key());
            return false;
        }
        NotificationPreferences preferences = preferencesRepository.findByUser(notification.addressee())
                .orElseGet(() -> NotificationPreferences.forUser(notification.addressee()));
        return preferences.isEnabled(notification.getType(), channel, handler.defaults());
    }

    private boolean isPushToMinor(Notification notification, NotificationChannel channel) {
        return channel == NotificationChannel.PUSH
                && !notification.isForGuardian()
                && members.isMinor(MemberId.fromUserId(notification.addressee()));
    }

    private Optional<String> emailOf(Notification notification) {
        return (notification.isForGuardian()
                ? guardianContactOf(notification).map(LegalGuardianContactDto::email)
                : members.findById(MemberId.fromUserId(notification.getRecipient())).map(MemberDto::email))
                .filter(StringUtils::hasText);
    }

    /**
     * A guardian copy outlives the guardianship it was created for, so delivery re-checks that the recipient
     * is still a guardian of the addressee.
     */
    private Optional<LegalGuardianContactDto> guardianContactOf(Notification guardianCopy) {
        return legalGuardians.guardiansOf(MemberId.fromUserId(guardianCopy.addressee())).stream()
                .filter(guardian -> guardian.userId().equals(guardianCopy.getRecipient()))
                .findFirst();
    }
}

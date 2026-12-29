package com.klabis.notifications.application;

import com.klabis.common.email.EmailComposer;
import com.klabis.common.email.EmailComposerDraftBuilder;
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
import com.klabis.notifications.domain.NotificationTypeHandler;
import org.jmolecules.ddd.annotation.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import java.util.Optional;

@Service
class NotificationDeliveryService implements NotificationDeliveryPort {

    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryService.class);
    private static final String SETTINGS_PATH = "/settings/notifications";

    private final NotificationRepository notificationRepository;
    private final NotificationPreferencesRepository preferencesRepository;
    private final NotificationTypes types;
    private final Members members;
    private final LegalGuardians legalGuardians;
    private final NotificationRendering rendering;
    private final EmailComposer emailComposer;
    private final EmailService emailService;
    private final NotificationProperties properties;
    private final PushNotifications pushNotifications;
    private final NotificationDevicesPort devicesPort;

    NotificationDeliveryService(NotificationRepository notificationRepository,
                                NotificationPreferencesRepository preferencesRepository,
                                NotificationTypes types, Members members,
                                LegalGuardians legalGuardians, NotificationRendering rendering,
                                EmailComposer emailComposer,
                                EmailService emailService, NotificationProperties properties,
                                PushNotifications pushNotifications,
                                NotificationDevicesPort devicesPort) {
        this.notificationRepository = notificationRepository;
        this.preferencesRepository = preferencesRepository;
        this.types = types;
        this.members = members;
        this.legalGuardians = legalGuardians;
        this.rendering = rendering;
        this.emailComposer = emailComposer;
        this.emailService = emailService;
        this.properties = properties;
        this.pushNotifications = pushNotifications;
        this.devicesPort = devicesPort;
    }

    @Override
    public void deliver(NotificationId notificationId, NotificationChannel channel) {
        Assert.isTrue(channel != NotificationChannel.FEED, "The feed is not a delivery channel");
        try {
            notificationRepository.findOne(NotificationFilter.all().withId(notificationId))
                    .filter(notification -> isDeliveredBy(notification, channel))
                    .ifPresent(notification -> send(notification, channel));
        } catch (RuntimeException e) {
            log.error("{} delivery of notification {} failed", nameOf(channel), notificationId.value(), e);
        }
    }

    private void send(Notification notification, NotificationChannel channel) {
        try {
            if (channel == NotificationChannel.EMAIL) {
                sendEmail(notification);
            } else {
                sendPush(notification);
            }
        } catch (RuntimeException e) {
            // The exception message is left out: a rendering failure may quote personal data
            log.error("{} delivery of notification {} of type '{}' failed ({})", nameOf(channel),
                    notification.getId().value(), notification.getType().key(), e.getClass().getName());
        }
    }

    private static String nameOf(NotificationChannel channel) {
        return channel == NotificationChannel.EMAIL ? "E-mail" : "Push";
    }

    @Async
    @Override
    public void sendTestPush(UserId recipient) {
        pushToDevices(recipient, new PushMessage("Notifikace fungují",
                "Na tomto zařízení budete dostávat oznámení z Klabisu.", SETTINGS_PATH));
    }

    private void sendEmail(Notification notification) {
        emailOf(notification).ifPresent(address -> emailService.send(composeEmail(address, notification)));
    }

    /**
     * The plain-text version is made of the feed texts, so that it does not depend on the HTML template.
     */
    private EmailMessage composeEmail(String address, Notification notification) {
        RenderedNotification feed = rendering.render(notification, NotificationChannel.FEED);
        return emailComposer.compose(EmailComposerDraftBuilder.builder()
                .to(address)
                .subject(rendering.renderTitle(notification, NotificationChannel.EMAIL))
                .heading(feed.title())
                .contentTemplate(rendering.emailTextTemplate(notification.getType()))
                .htmlContent(() -> rendering.renderText(notification, NotificationChannel.EMAIL))
                .textContent(feed.text())
                .action(feed.targetPath() == null ? null
                        : new EmailComposer.Link("Otevřít v Klabisu", absolute(feed.targetPath())))
                .footerLink(new EmailComposer.Link("Nastavení notifikací", absolute(SETTINGS_PATH)))
                .build());
    }

    private String absolute(String path) {
        return properties.baseUrl() + path;
    }

    private void sendPush(Notification notification) {
        if (notification.isForGuardian() && guardianContactOf(notification).isEmpty()) {
            return;
        }
        RenderedNotification rendered = rendering.render(notification, NotificationChannel.PUSH);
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
        NotificationTypeHandler<?> handler = types.find(notification.getType()).orElse(null);
        if (handler == null) {
            log.warn("Notification {} of type '{}' has no registered handler, delivery skipped",
                    notification.getId().value(), notification.getType().key());
            return false;
        }
        NotificationPreferences preferences = preferencesRepository.findByUser(notification.addressee())
                .orElseGet(() -> NotificationPreferences.forUser(notification.addressee()));
        return preferences.isEnabled(handler.category(), channel);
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

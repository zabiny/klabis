package com.klabis.notifications.infrastructure.delivery;

import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import com.klabis.notifications.PushMessage;
import com.klabis.notifications.PushNotifications;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationCreated;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.infrastructure.rendering.NotificationMessageFactory;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.infrastructure.rendering.RenderedNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

@Component
class PushDeliveryListener {

    private static final Logger log = LoggerFactory.getLogger(PushDeliveryListener.class);

    private final NotificationRepository notificationRepository;
    private final DeliveryPolicy deliveryPolicy;
    private final NotificationRenderer renderer;
    private final NotificationMessageFactory messageFactory;
    private final PushNotifications pushNotifications;
    private final LegalGuardians legalGuardians;

    PushDeliveryListener(NotificationRepository notificationRepository, DeliveryPolicy deliveryPolicy,
                         NotificationRenderer renderer, NotificationMessageFactory messageFactory,
                         PushNotifications pushNotifications, LegalGuardians legalGuardians) {
        this.notificationRepository = notificationRepository;
        this.deliveryPolicy = deliveryPolicy;
        this.renderer = renderer;
        this.messageFactory = messageFactory;
        this.pushNotifications = pushNotifications;
        this.legalGuardians = legalGuardians;
    }

    @ApplicationModuleListener
    void on(NotificationCreated event) {
        try {
            deliver(event);
        } catch (RuntimeException e) {
            log.error("Push delivery of notification {} failed", event.notificationId().value(), e);
        }
    }

    private void deliver(NotificationCreated event) {
        notificationRepository.findOne(NotificationFilter.all().withId(event.notificationId()))
                .filter(notification -> deliveryPolicy.isDeliveredBy(notification, NotificationChannel.PUSH))
                .filter(this::isRecipientStillAllowed)
                .ifPresent(notification -> {
                    RenderedNotification rendered = renderer.render(notification, NotificationChannel.PUSH);
                    String targetPath = messageFactory.targetPath(notification).orElse(null);
                    pushNotifications.send(notification.getRecipient(),
                            new PushMessage(rendered.title(), rendered.text(), targetPath));
                });
    }

    private boolean isRecipientStillAllowed(Notification notification) {
        return !notification.isForGuardian()
                || legalGuardians.guardiansOf(MemberId.fromUserId(notification.addressee())).stream()
                .anyMatch(guardian -> guardian.userId().equals(notification.getRecipient().uuid()));
    }
}

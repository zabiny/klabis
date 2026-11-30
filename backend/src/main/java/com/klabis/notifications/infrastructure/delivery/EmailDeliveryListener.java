package com.klabis.notifications.infrastructure.delivery;

import com.klabis.common.email.EmailMessage;
import com.klabis.common.email.EmailService;
import com.klabis.members.LegalGuardianContactDto;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.application.NotificationProperties;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationCreated;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.infrastructure.rendering.RenderedNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Optional;

@Component
class EmailDeliveryListener {

    private static final Logger log = LoggerFactory.getLogger(EmailDeliveryListener.class);

    private final NotificationRepository notificationRepository;
    private final DeliveryPolicy deliveryPolicy;
    private final NotificationRenderer renderer;
    private final Members members;
    private final LegalGuardians legalGuardians;
    private final EmailService emailService;
    private final String baseUrl;

    EmailDeliveryListener(NotificationRepository notificationRepository, DeliveryPolicy deliveryPolicy,
                          NotificationRenderer renderer, Members members, LegalGuardians legalGuardians,
                          EmailService emailService, NotificationProperties properties) {
        this.notificationRepository = notificationRepository;
        this.deliveryPolicy = deliveryPolicy;
        this.renderer = renderer;
        this.members = members;
        this.legalGuardians = legalGuardians;
        this.emailService = emailService;
        this.baseUrl = properties.baseUrl();
    }

    @ApplicationModuleListener
    void on(NotificationCreated event) {
        try {
            deliver(event);
        } catch (RuntimeException e) {
            log.error("E-mail delivery of notification {} failed", event.notificationId().value(), e);
        }
    }

    private void deliver(NotificationCreated event) {
        notificationRepository.findOne(NotificationFilter.all().withId(event.notificationId()))
                .filter(notification -> deliveryPolicy.isDeliveredBy(notification, NotificationChannel.EMAIL))
                .ifPresent(this::send);
    }

    private void send(Notification notification) {
        emailOf(notification).ifPresent(address -> {
            RenderedNotification rendered = renderer.render(notification, NotificationChannel.EMAIL, baseUrl);
            emailService.send(EmailMessage.html(address, rendered.title(), rendered.text()));
        });
    }

    private Optional<String> emailOf(Notification notification) {
        return (notification.isForGuardian() ? guardianEmail(notification) : ownEmail(notification))
                .filter(StringUtils::hasText);
    }

    private Optional<String> ownEmail(Notification notification) {
        return members.findById(MemberId.fromUserId(notification.getRecipient())).map(MemberDto::email);
    }

    private Optional<String> guardianEmail(Notification notification) {
        return legalGuardians.guardiansOf(MemberId.fromUserId(notification.addressee())).stream()
                .filter(guardian -> guardian.userId().equals(notification.getRecipient().uuid()))
                .findFirst()
                .map(LegalGuardianContactDto::email);
    }
}

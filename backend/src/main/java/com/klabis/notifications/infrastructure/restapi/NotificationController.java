package com.klabis.notifications.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.ModelWithDomainPostprocessor;
import com.klabis.common.ui.RootModel;
import com.klabis.common.users.ActingUser;
import com.klabis.common.users.UserId;
import com.klabis.notifications.PushMessage;
import com.klabis.notifications.PushNotifications;
import com.klabis.notifications.application.NotificationDevicesPort;
import com.klabis.notifications.application.NotificationDevicesPort.RegisterDeviceCommand;
import com.klabis.notifications.application.NotificationFeedPort;
import com.klabis.notifications.application.VapidProperties;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationDeviceId;
import com.klabis.notifications.domain.NotificationId;
import com.klabis.notifications.domain.PushEndpoint;
import com.klabis.notifications.domain.PushKeys;
import com.klabis.notifications.infrastructure.rendering.NotificationMessageFactory;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.infrastructure.rendering.RenderedNotification;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.PagedModel;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.klabis.common.ui.HalFormsSupport.klabisAfford;
import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@PrimaryAdapter
@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
class NotificationController implements NotificationsApi {

    private static final Logger log = LoggerFactory.getLogger(NotificationController.class);

    private final NotificationDevicesPort devicesPort;
    private final VapidProperties vapidProperties;
    private final PushNotifications pushNotifications;
    private final NotificationFeedPort feedPort;
    private final NotificationRenderer renderer;
    private final NotificationMessageFactory messageFactory;

    NotificationController(NotificationDevicesPort devicesPort, VapidProperties vapidProperties,
                           PushNotifications pushNotifications, NotificationFeedPort feedPort,
                           NotificationRenderer renderer, NotificationMessageFactory messageFactory) {
        this.devicesPort = devicesPort;
        this.pushNotifications = pushNotifications;
        this.vapidProperties = vapidProperties;
        this.feedPort = feedPort;
        this.renderer = renderer;
        this.messageFactory = messageFactory;
    }

    @Override
    public ResponseEntity<NotificationSettings> getNotificationSettings(@ActingUser UserId currentUserId) {
        var devices = devicesPort.listDevices(currentUserId).stream()
                .map(device -> EntityModel.of(NotificationDeviceBuilder.builder()
                        .id(device.getId().value())
                        .description(device.getDescription())
                        .enabledAt(device.getEnabledAt())
                        .endpoint(device.getEndpoint().url())
                        .build()))
                .toList();

        NotificationSettings settings = NotificationSettingsBuilder.builder()
                .vapidPublicKey(vapidProperties.publicKey())
                .devices(devices)
                .build();

        HalResponseContext.setDomain(settings);
        return ResponseEntity.ok(settings);
    }

    @Override
    public ResponseEntity<Void> registerNotificationDevice(RegisterNotificationDeviceRequest request,
                                                           @ActingUser UserId currentUserId, String userAgent) {
        var device = devicesPort.registerDevice(new RegisterDeviceCommand(
                currentUserId,
                new PushEndpoint(request.endpoint()),
                new PushKeys(request.p256dh(), request.auth()),
                userAgent));

        return ResponseEntity.created(linkTo(methodOn(NotificationsApi.class)
                .removeNotificationDevice(device.getId().value(), null)).toUri()).build();
    }

    @Override
    public ResponseEntity<Void> removeNotificationDevice(UUID deviceId, @ActingUser UserId currentUserId) {
        devicesPort.removeDevice(currentUserId, new NotificationDeviceId(deviceId));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> sendTestNotification(@ActingUser UserId currentUserId) {
        pushNotifications.send(currentUserId, new PushMessage("Notifikace fungují",
                "Na tomto zařízení budete dostávat oznámení z Klabisu.", "/notifications"));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Page<NotificationFeedItem>> getNotificationFeed(
            @PageableDefault(size = 20) Pageable pageable, @ActingUser UserId currentUserId) {
        // The feed is always newest first, so a client-supplied sort is dropped rather than passed to the query.
        Pageable newestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        Page<Notification> page = feedPort.listFeed(currentUserId, newestFirst);

        HalResponseContext.setContext(new FeedState(feedPort.unreadCount(currentUserId) > 0));
        List<Notification> renderable = new ArrayList<>();
        List<NotificationFeedItem> items = new ArrayList<>();
        for (Notification notification : page.getContent()) {
            try {
                items.add(toFeedItem(notification));
                renderable.add(notification);
            } catch (RuntimeException e) {
                log.warn("Skipping notification {} in feed, rendering failed", notification.getId(), e);
            }
        }
        HalResponseContext.setDomainList(renderable);
        return ResponseEntity.ok(new PageImpl<>(items, page.getPageable(), page.getTotalElements()));
    }

    @Override
    public ResponseEntity<UnreadNotificationCount> getUnreadNotificationCount(@ActingUser UserId currentUserId) {
        UnreadNotificationCount count = UnreadNotificationCountBuilder.builder()
                .unreadCount(feedPort.unreadCount(currentUserId))
                .build();
        HalResponseContext.markHalResource();
        return ResponseEntity.ok(count);
    }

    @Override
    public ResponseEntity<Void> markNotificationRead(UUID notificationId, @ActingUser UserId currentUserId) {
        feedPort.markRead(currentUserId, new NotificationId(notificationId));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> markAllNotificationsRead(@ActingUser UserId currentUserId) {
        feedPort.markAllRead(currentUserId);
        return ResponseEntity.noContent().build();
    }

    private NotificationFeedItem toFeedItem(Notification notification) {
        RenderedNotification rendered = renderer.render(notification, NotificationChannel.FEED);
        return NotificationFeedItemBuilder.builder()
                .id(notification.getId().value())
                .type(notification.getType().key())
                .title(rendered.title())
                .text(rendered.text())
                .createdAt(notification.getOccurredAt())
                .read(notification.isRead())
                .targetPath(messageFactory.targetPath(notification).orElse(null))
                .build();
    }
}

record FeedState(boolean hasUnread) {
}

@MvcComponent
class NotificationFeedPostprocessor
        implements RepresentationModelProcessor<PagedModel<EntityModel<NotificationFeedItem>>> {

    @Override
    public PagedModel<EntityModel<NotificationFeedItem>> process(PagedModel<EntityModel<NotificationFeedItem>> model) {
        boolean hasUnread = HalResponseContext.findContext(FeedState.class).map(FeedState::hasUnread).orElse(false);
        if (hasUnread) {
            model.mapLink(IanaLinkRelations.SELF, self -> (Link) self.andAffordances(
                    klabisAfford(methodOn(NotificationsApi.class).markAllNotificationsRead(null))));
        }
        klabisLinkTo(methodOn(NotificationsApi.class).getNotificationSettings(null))
                .ifPresent(link -> model.add(link.withRel("notificationSettings")));
        return model;
    }
}

@MvcComponent
class NotificationFeedItemPostprocessor extends ModelWithDomainPostprocessor<NotificationFeedItem, Notification> {

    @Override
    public void process(EntityModel<NotificationFeedItem> model, Notification notification) {
        if (notification.isRead()) {
            return;
        }
        var markRead = methodOn(NotificationsApi.class).markNotificationRead(notification.getId().value(), null);
        klabisLinkTo(markRead).ifPresent(link -> model.add(link.withSelfRel().andAffordances(klabisAfford(markRead))));
    }
}

@MvcComponent
class NotificationSettingsPostprocessor implements RepresentationModelProcessor<EntityModel<NotificationSettings>> {

    @Override
    public EntityModel<NotificationSettings> process(EntityModel<NotificationSettings> model) {
        boolean hasDevice = model.getContent() != null && !model.getContent().devices().isEmpty();
        klabisLinkTo(methodOn(NotificationsApi.class).getNotificationSettings(null))
                .ifPresent(link -> {
                    var affordances = new ArrayList<>(klabisAfford(
                            methodOn(NotificationsApi.class).registerNotificationDevice(null, null, null)));
                    if (hasDevice) {
                        affordances.addAll(klabisAfford(methodOn(NotificationsApi.class).sendTestNotification(null)));
                    }
                    model.add(link.withSelfRel().andAffordances(affordances));
                });
        return model;
    }
}

@MvcComponent
class NotificationsRootPostprocessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    // MvcComponents are scanned in every web slice, including those that do not bind properties.
    private final ObjectProvider<VapidProperties> vapidProperties;

    NotificationsRootPostprocessor(ObjectProvider<VapidProperties> vapidProperties) {
        this.vapidProperties = vapidProperties;
    }

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        VapidProperties properties = vapidProperties.getIfAvailable();
        if (properties == null || !properties.isConfigured()) {
            return model;
        }
        klabisLinkTo(methodOn(NotificationsApi.class).getNotificationSettings(null))
                .ifPresent(link -> model.add(link.withRel("notifications")));
        return model;
    }
}

@MvcComponent
class NotificationFeedRootPostprocessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        klabisLinkTo(methodOn(NotificationsApi.class).getNotificationFeed(Pageable.unpaged(), null))
                .ifPresent(link -> model.add(link.withRel("notificationFeed")));
        klabisLinkTo(methodOn(NotificationsApi.class).getUnreadNotificationCount(null))
                .ifPresent(link -> model.add(link.withRel("unreadNotificationCount")));
        return model;
    }
}

@MvcComponent
class NotificationDeviceItemPostprocessor implements RepresentationModelProcessor<EntityModel<NotificationDevice>> {

    @Override
    public EntityModel<NotificationDevice> process(EntityModel<NotificationDevice> model) {
        UUID deviceId = model.getContent().id();
        var removeDevice = methodOn(NotificationsApi.class).removeNotificationDevice(deviceId, null);
        klabisLinkTo(removeDevice)
                .ifPresent(link -> model.add(link.withSelfRel().andAffordances(klabisAfford(removeDevice))));
        return model;
    }
}

@MvcComponent
class UnreadNotificationCountPostprocessor implements RepresentationModelProcessor<EntityModel<UnreadNotificationCount>> {

    @Override
    public EntityModel<UnreadNotificationCount> process(EntityModel<UnreadNotificationCount> model) {
        klabisLinkTo(methodOn(NotificationsApi.class).getUnreadNotificationCount(null))
                .ifPresent(link -> model.add(link.withSelfRel()));
        return model;
    }
}

package com.klabis.notifications.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.ModelWithDomainPostprocessor;
import com.klabis.common.ui.RootModel;
import com.klabis.common.users.ActingUser;
import com.klabis.common.users.UserId;
import com.klabis.notifications.application.NotificationDeliveryPort;
import com.klabis.notifications.application.NotificationDevicesPort;
import com.klabis.notifications.application.NotificationDevicesPort.RegisterDeviceCommand;
import com.klabis.notifications.application.NotificationFeedPort;
import com.klabis.notifications.application.NotificationFeedPort.NotificationFeed;
import com.klabis.notifications.application.NotificationPreferencesPort;
import com.klabis.notifications.application.NotificationPreferencesPort.PreferenceChange;
import com.klabis.notifications.application.NotificationSettingsPort;
import com.klabis.notifications.application.NotificationSettingsPort.MinorView;
import com.klabis.notifications.application.NotificationSettingsPort.PreferenceView;
import com.klabis.notifications.application.NotificationSettingsPort.SettingsView;
import com.klabis.notifications.application.RenderedNotification;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationCategory;
import com.klabis.notifications.domain.NotificationDeviceId;
import com.klabis.notifications.domain.NotificationId;
import com.klabis.notifications.domain.PushEndpoint;
import com.klabis.notifications.domain.PushKeys;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.PagedModel;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.klabis.notifications.infrastructure.restapi.NotificationLinks.addSelfWithAffordances;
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
    private final NotificationDeliveryPort deliveryPort;
    private final NotificationFeedPort feedPort;
    private final NotificationPreferencesPort preferencesPort;
    private final NotificationSettingsPort settingsPort;

    NotificationController(NotificationDevicesPort devicesPort, NotificationDeliveryPort deliveryPort,
                           NotificationFeedPort feedPort, NotificationPreferencesPort preferencesPort,
                           NotificationSettingsPort settingsPort) {
        this.devicesPort = devicesPort;
        this.deliveryPort = deliveryPort;
        this.feedPort = feedPort;
        this.preferencesPort = preferencesPort;
        this.settingsPort = settingsPort;
    }

    @Override
    public ResponseEntity<NotificationSettings> getNotificationSettings(@ActingUser UserId currentUserId) {
        SettingsView view = settingsPort.settingsOf(currentUserId);

        var devices = view.devices().stream()
                .map(device -> EntityModel.of(NotificationDeviceBuilder.builder()
                        .id(device.getId().value())
                        .description(device.getDescription())
                        .enabledAt(device.getEnabledAt())
                        .endpoint(device.getEndpoint().url())
                        .build()))
                .toList();

        NotificationSettings settings = NotificationSettingsBuilder.builder()
                .vapidPublicKey(view.vapidPublicKey())
                .pushAvailable(view.pushAvailable())
                .managedByGuardians(view.managedByGuardians())
                .preferences(preferenceRows(view.preferences()))
                .devices(devices)
                .minors(view.minors().stream().map(this::toMinorSettings).map(EntityModel::of).toList())
                .build();

        HalResponseContext.setDomain(settings);
        HalResponseContext.setContext(new SettingsState(currentUserId.uuid()));
        return ResponseEntity.ok(settings);
    }

    private NotificationMinorSettings toMinorSettings(MinorView minor) {
        return NotificationMinorSettingsBuilder.builder()
                .memberId(minor.memberId())
                .firstName(minor.firstName())
                .lastName(minor.lastName())
                .preferences(preferenceRows(minor.preferences()))
                .build();
    }

    @Override
    public ResponseEntity<Void> updateNotificationPreferences(UUID memberId,
                                                              UpdateNotificationPreferencesRequest request) {
        List<PreferenceChange> changes = request.preferences().stream()
                .map(change -> new PreferenceChange(change.category(), change.push(), change.email()))
                .toList();
        preferencesPort.changePreferences(new UserId(memberId), changes);
        return ResponseEntity.noContent().build();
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
        deliveryPort.sendTestPush(currentUserId);
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Page<NotificationFeedItem>> getNotificationFeed(
            String category, Boolean unread, @PageableDefault(size = 20) Pageable pageable,
            @ActingUser UserId currentUserId) {
        NotificationFeed feed = feedPort.listFeed(currentUserId, category, unread, pageable);
        Page<Notification> page = feed.page();

        HalResponseContext.setContext(new FeedState(feed.hasUnread()));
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
    public ResponseEntity<List<NotificationCategoryOption>> getNotificationCategories() {
        List<NotificationCategory> categories = List.of(NotificationCategory.values());
        List<NotificationCategoryOption> options = categories.stream()
                .map(category -> NotificationCategoryOptionBuilder.builder()
                        .category(category.key())
                        .label(category.label())
                        .build())
                .toList();
        // Without a domain list HalResponseBodyAdvice leaves the payload a bare JSON array instead of a HAL collection.
        HalResponseContext.setDomainList(categories);
        return ResponseEntity.ok(options);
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

    private List<NotificationPreference> preferenceRows(List<PreferenceView> preferences) {
        return preferences.stream()
                .map(row -> NotificationPreferenceBuilder.builder()
                        .category(row.category().key())
                        .label(row.category().label())
                        .push(row.push())
                        .email(row.email())
                        .build())
                .toList();
    }

    private NotificationFeedItem toFeedItem(Notification notification) {
        RenderedNotification rendered = feedPort.renderForFeed(notification);
        return NotificationFeedItemBuilder.builder()
                .id(notification.getId().value())
                .type(notification.getType().key())
                .title(rendered.title())
                .text(rendered.text())
                .createdAt(notification.getOccurredAt())
                .read(notification.isRead())
                .targetPath(rendered.targetPath())
                .build();
    }
}

final class NotificationLinks {

    private NotificationLinks() {
    }

    static void addSelfWithAffordances(RepresentationModel<?> model, Object invocation) {
        klabisLinkTo(invocation).ifPresent(link -> model.add(link.withSelfRel().andAffordances(klabisAfford(invocation))));
    }
}

record FeedState(boolean hasUnread) {
}

record SettingsState(UUID userId) {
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
        klabisLinkTo(methodOn(NotificationsApi.class).getNotificationCategories())
                .ifPresent(link -> model.add(link.withRel("notificationCategories")));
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
        addSelfWithAffordances(model,
                methodOn(NotificationsApi.class).markNotificationRead(notification.getId().value(), null));
    }
}

@MvcComponent
class NotificationSettingsPostprocessor implements RepresentationModelProcessor<EntityModel<NotificationSettings>> {

    @Override
    public EntityModel<NotificationSettings> process(EntityModel<NotificationSettings> model) {
        NotificationSettings settings = model.getContent();
        UUID userId = HalResponseContext.findContext(SettingsState.class).map(SettingsState::userId)
                .orElseThrow(() -> new IllegalStateException("Notification settings rendered without SettingsState"));
        var affordances = new ArrayList<>(klabisAfford(
                methodOn(NotificationsApi.class).updateNotificationPreferences(userId, null)));
        if (settings.pushAvailable()) {
            affordances.addAll(klabisAfford(
                    methodOn(NotificationsApi.class).registerNotificationDevice(null, null, null)));
            if (!settings.devices().isEmpty()) {
                affordances.addAll(klabisAfford(methodOn(NotificationsApi.class).sendTestNotification(null)));
            }
        }
        klabisLinkTo(methodOn(NotificationsApi.class).getNotificationSettings(null))
                .ifPresent(link -> model.add(link.withSelfRel().andAffordances(affordances)));
        return model;
    }
}

@MvcComponent
class NotificationMinorSettingsPostprocessor
        implements RepresentationModelProcessor<EntityModel<NotificationMinorSettings>> {

    @Override
    public EntityModel<NotificationMinorSettings> process(EntityModel<NotificationMinorSettings> model) {
        UUID memberId = model.getContent().memberId();
        addSelfWithAffordances(model, methodOn(NotificationsApi.class).updateNotificationPreferences(memberId, null));
        return model;
    }
}

@MvcComponent
class NotificationsRootPostprocessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        klabisLinkTo(methodOn(NotificationsApi.class).getNotificationSettings(null))
                .ifPresent(link -> model.add(link.withRel("settings")));
        klabisLinkTo(methodOn(NotificationsApi.class).getNotificationFeed(null, null, Pageable.unpaged(), null))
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
        addSelfWithAffordances(model, methodOn(NotificationsApi.class).removeNotificationDevice(deviceId, null));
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

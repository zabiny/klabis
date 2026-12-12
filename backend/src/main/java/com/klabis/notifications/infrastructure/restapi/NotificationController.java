package com.klabis.notifications.infrastructure.restapi;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.ModelWithDomainPostprocessor;
import com.klabis.common.ui.RootModel;
import com.klabis.common.users.ActingUser;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.application.NotificationDeliveryPort;
import com.klabis.notifications.application.PushMessage;
import com.klabis.notifications.application.RenderedNotification;
import com.klabis.notifications.application.NotificationDevicesPort;
import com.klabis.notifications.application.NotificationDevicesPort.RegisterDeviceCommand;
import com.klabis.notifications.application.NotificationFeedPort;
import com.klabis.notifications.application.NotificationPreferencesPort;
import com.klabis.notifications.application.NotificationPreferencesPort.PreferenceChoice;
import com.klabis.notifications.application.DuplicateNotificationTypeException;
import com.klabis.notifications.application.UnknownNotificationTypeException;
import com.klabis.notifications.application.VapidProperties;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationDeviceId;
import com.klabis.notifications.domain.NotificationId;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.PushEndpoint;
import com.klabis.notifications.domain.PushKeys;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.domain.NotificationTypeHandler;
import com.klabis.notifications.infrastructure.types.NotificationTypeRegistry;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.data.domain.Page;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.util.Assert;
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
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.klabis.notifications.infrastructure.restapi.NotificationLinks.addSelfWithAffordances;
import static com.klabis.common.ui.HalFormsSupport.klabisAfford;
import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;
import static org.springframework.util.StringUtils.hasText;

@PrimaryAdapter
@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
class NotificationController implements NotificationsApi {

    private static final int MAX_FEED_PAGE_SIZE = 500;

    private static final Logger log = LoggerFactory.getLogger(NotificationController.class);

    private final NotificationDevicesPort devicesPort;
    private final VapidProperties vapidProperties;
    private final NotificationDeliveryPort deliveryPort;
    private final NotificationFeedPort feedPort;
    private final NotificationRenderer renderer;
    private final NotificationPreferencesPort preferencesPort;
    private final NotificationTypeRegistry registry;
    private final AuthorizationEvaluator authorizationEvaluator;
    private final Members members;

    NotificationController(NotificationDevicesPort devicesPort, VapidProperties vapidProperties,
                           NotificationDeliveryPort deliveryPort, NotificationFeedPort feedPort,
                           NotificationRenderer renderer,
                           NotificationPreferencesPort preferencesPort, NotificationTypeRegistry registry,
                           AuthorizationEvaluator authorizationEvaluator, Members members) {
        this.devicesPort = devicesPort;
        this.deliveryPort = deliveryPort;
        this.vapidProperties = vapidProperties;
        this.feedPort = feedPort;
        this.renderer = renderer;
        this.preferencesPort = preferencesPort;
        this.registry = registry;
        this.authorizationEvaluator = authorizationEvaluator;
        this.members = members;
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

        boolean pushAvailable = vapidProperties.isConfigured();
        NotificationPreferences preferences = preferencesPort.preferencesOf(currentUserId);

        NotificationSettings settings = NotificationSettingsBuilder.builder()
                .vapidPublicKey(pushAvailable ? vapidProperties.publicKey() : null)
                .pushAvailable(pushAvailable)
                .managedByGuardians(!authorizationEvaluator.has(Authority.NOTIFICATIONS_MANAGE_SETTINGS,
                        TargetRef.member(currentUserId.uuid())))
                .preferences(preferenceRows(preferences))
                .devices(devices)
                .minors(managedMinors(currentUserId))
                .build();

        HalResponseContext.setDomain(settings);
        HalResponseContext.setContext(new SettingsState(currentUserId.uuid()));
        return ResponseEntity.ok(settings);
    }

    private List<EntityModel<NotificationMinorSettings>> managedMinors(UserId currentUserId) {
        Set<MemberId> managed = authorizationEvaluator.targetIdsOf(Authority.NOTIFICATIONS_MANAGE_SETTINGS, TargetType.MEMBER)
                .stream()
                .filter(id -> !id.equals(currentUserId.uuid()))
                .map(id -> MemberId.fromUserId(new UserId(id)))
                .filter(members::isMinor)
                .collect(Collectors.toSet());
        if (managed.isEmpty()) {
            return List.of();
        }
        return members.findByIds(managed).values().stream()
                .sorted(Comparator.comparing(MemberDto::lastName).thenComparing(MemberDto::firstName))
                .map(this::toMinorSettings)
                .map(EntityModel::of)
                .toList();
    }

    private NotificationMinorSettings toMinorSettings(MemberDto member) {
        NotificationPreferences preferences = preferencesPort.preferencesOf(new UserId(member.memberId()));
        return NotificationMinorSettingsBuilder.builder()
                .memberId(member.memberId())
                .firstName(member.firstName())
                .lastName(member.lastName())
                .preferences(preferenceRows(preferences))
                .build();
    }

    @Override
    public ResponseEntity<Void> updateNotificationPreferences(UUID memberId,
                                                              UpdateNotificationPreferencesRequest request) {
        Set<String> seen = new HashSet<>();
        List<PreferenceChoice> choices = new ArrayList<>();
        for (NotificationPreferenceChange change : request.preferences()) {
            if (!seen.add(change.type())) {
                throw new DuplicateNotificationTypeException(change.type());
            }
            NotificationType type = new NotificationType(change.type());
            NotificationTypeHandler<?> handler = registry.findHandler(type)
                    .orElseThrow(() -> new UnknownNotificationTypeException(change.type()));
            choices.add(new PreferenceChoice(type, handler.defaults(), change.push(), change.email()));
        }
        preferencesPort.changePreferences(new UserId(memberId), choices);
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
        deliveryPort.pushToDevicesOf(currentUserId, new PushMessage("Notifikace fungují",
                "Na tomto zařízení budete dostávat oznámení z Klabisu.", "/settings/notifications"));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Page<NotificationFeedItem>> getNotificationFeed(
            String type, Boolean unread, @PageableDefault(size = 20) Pageable pageable,
            @ActingUser UserId currentUserId) {
        // The generated interface cannot validate the page size (the spec maximum is folded into Pageable), so the cap is enforced here.
        Assert.isTrue(pageable.getPageSize() <= MAX_FEED_PAGE_SIZE, "size must not exceed " + MAX_FEED_PAGE_SIZE);
        // The feed is always newest first, so a client-supplied sort is dropped rather than passed to the query.
        Pageable newestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        Page<Notification> page = feedPort.listFeed(currentUserId, hasText(type) ? new NotificationType(type) : null,
                Boolean.TRUE.equals(unread), newestFirst);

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
    public ResponseEntity<List<NotificationTypeOption>> getNotificationTypes() {
        List<NotificationTypeHandler<?>> handlers = registry.all();
        List<NotificationTypeOption> options = handlers.stream()
                .map(handler -> NotificationTypeOptionBuilder.builder()
                        .type(handler.type().key())
                        .label(handler.label())
                        .build())
                .toList();
        // Without a domain list HalResponseBodyAdvice leaves the payload a bare JSON array instead of a HAL collection.
        HalResponseContext.setDomainList(handlers);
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

    private List<NotificationPreference> preferenceRows(NotificationPreferences preferences) {
        return registry.all().stream()
                .map(handler -> NotificationPreferenceBuilder.builder()
                        .type(handler.type().key())
                        .label(handler.label())
                        .push(preferences.isEnabled(handler.type(), NotificationChannel.PUSH, handler.defaults()))
                        .email(preferences.isEnabled(handler.type(), NotificationChannel.EMAIL, handler.defaults()))
                        .build())
                .toList();
    }

    private NotificationFeedItem toFeedItem(Notification notification) {
        RenderedNotification rendered = renderer.render(notification, NotificationChannel.FEED, "");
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
        klabisLinkTo(methodOn(NotificationsApi.class).getNotificationTypes())
                .ifPresent(link -> model.add(link.withRel("notificationTypes")));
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

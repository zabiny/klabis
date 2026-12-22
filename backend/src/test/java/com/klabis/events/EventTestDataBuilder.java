package com.klabis.events;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.events.domain.AccommodationOffer;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRanking;
import com.klabis.events.domain.EventRegisterCommandBuilder;
import com.klabis.events.domain.EventRegistrationCreateEventRegistrationBuilder;
import com.klabis.common.domain.Money;
import com.klabis.members.MemberId;
import com.klabis.events.EventCategoryId;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.events.domain.SiPolicy;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportOffer;
import com.klabis.events.domain.EventStatus;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.events.EventTypeId;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

public class EventTestDataBuilder {

    private String name = "Test Event";
    private LocalDate eventDate = LocalDate.of(2025, 7, 10);
    private String location = "Test Location";
    private String organizer = "Test Organizer";
    private WebsiteUrl websiteUrl = null;
    private LinkedHashSet<MemberId> coordinators = new LinkedHashSet<>();
    private RegistrationDeadlines registrationDeadlines = RegistrationDeadlines.none();
    private EventId eventId = new EventId(UUID.randomUUID());
    private EventTypeId eventTypeId = null;
    private List<EventRegistration> registrations = new ArrayList<>();
    private List<EventCategory> categories = List.of();
    private AuditMetadata auditMetadata = null;
    private EventRanking ranking = null;
    private Money baseEntryFee = null;
    private TransportOffer transportOffer = TransportOffer.none();
    private boolean sharedAccommodationEnabled = false;
    private Capacity accommodationCapacity = Capacity.unlimited();
    private SiPolicy siPolicy = SiPolicy.defaultPolicy();
    private String memberInfo = null;
    private List<com.klabis.events.domain.Car> cars = List.of();

    private EventTestDataBuilder() {
    }

    public static EventTestDataBuilder anEvent() {
        return new EventTestDataBuilder();
    }

    public static EventTestDataBuilder anEventWithId(EventId eventId) {
        EventTestDataBuilder result = anEvent();
        result.eventId = eventId;
        return result;
    }

    public EventTestDataBuilder addRegistration(EventRegistration registration) {
        registrations.add(registration);
        return this;
    }

    public EventTestDataBuilder addRegistrations(List<EventRegistration> registrations) {
        this.registrations.addAll(registrations);
        return this;
    }

    public EventTestDataBuilder withMemberInfo(String memberInfo) {
        this.memberInfo = memberInfo;
        return this;
    }

    public EventTestDataBuilder withName(String name) {
        this.name = name;
        return this;
    }

    public EventTestDataBuilder withDate(LocalDate eventDate) {
        this.eventDate = eventDate;
        return this;
    }

    public EventTestDataBuilder withLocation(String location) {
        this.location = location;
        return this;
    }

    public EventTestDataBuilder withOrganizer(String organizer) {
        this.organizer = organizer;
        return this;
    }

    public EventTestDataBuilder withWebsiteUrl(String url) {
        this.websiteUrl = WebsiteUrl.of(url);
        return this;
    }

    public EventTestDataBuilder withCoordinator(MemberId coordinatorId) {
        this.coordinators = new LinkedHashSet<>();
        if (coordinatorId != null) {
            this.coordinators.add(coordinatorId);
        }
        return this;
    }

    public EventTestDataBuilder withCoordinators(LinkedHashSet<MemberId> coordinators) {
        this.coordinators = coordinators != null ? coordinators : new LinkedHashSet<>();
        return this;
    }

    public EventTestDataBuilder withRegistrationDeadline(LocalDate registrationDeadline) {
        this.registrationDeadlines = registrationDeadline != null
                ? RegistrationDeadlines.single(registrationDeadline)
                : RegistrationDeadlines.none();
        return this;
    }

    public EventTestDataBuilder withRegistrationDeadlines(RegistrationDeadlines registrationDeadlines) {
        this.registrationDeadlines = registrationDeadlines != null ? registrationDeadlines : RegistrationDeadlines.none();
        return this;
    }

    public EventTestDataBuilder withEventTypeId(EventTypeId eventTypeId) {
        this.eventTypeId = eventTypeId;
        return this;
    }

    public EventTestDataBuilder withCategories(List<EventCategory> categories) {
        this.categories = categories;
        return this;
    }

    public EventTestDataBuilder withCategoryNames(String... names) {
        this.categories = java.util.Arrays.stream(names).map(EventCategory::create).toList();
        return this;
    }

    public EventTestDataBuilder withRanking(EventRanking ranking) {
        this.ranking = ranking;
        return this;
    }

    public EventTestDataBuilder withBaseEntryFee(Money baseEntryFee) {
        this.baseEntryFee = baseEntryFee;
        return this;
    }

    public EventTestDataBuilder withSharedTransportEnabled(boolean enabled) {
        return withTransportMode(enabled ? TransportMode.CLUB_BUS : TransportMode.NONE);
    }

    public EventTestDataBuilder withTransportOffer(TransportOffer offer) {
        this.transportOffer = offer;
        return this;
    }

    public EventTestDataBuilder withCars(List<com.klabis.events.domain.Car> cars) {
        this.cars = cars;
        return this;
    }

    public EventTestDataBuilder withTransportMode(TransportMode mode) {
        this.transportOffer = TransportOffer.of(mode);
        return this;
    }

    public EventTestDataBuilder withSiPolicy(SiPolicy siPolicy) {
        this.siPolicy = siPolicy;
        return this;
    }

    public EventTestDataBuilder withSharedAccommodationEnabled(boolean enabled) {
        this.sharedAccommodationEnabled = enabled;
        return this;
    }

    public EventTestDataBuilder withAccommodationCapacity(Capacity capacity) {
        this.accommodationCapacity = capacity;
        return this;
    }

    public static EventRegistration aRegistration(MemberId memberId, SiCardNumber siCardNumber) {
        return aRegistration(memberId, siCardNumber, null, Instant.now());
    }

    public static EventRegistration aRegistration(MemberId memberId, SiCardNumber siCardNumber, Instant registeredAt) {
        return aRegistration(memberId, siCardNumber, null, registeredAt);
    }

    public static EventRegistration aRegistration(MemberId memberId, SiCardNumber siCardNumber,
                                                  EventCategoryId categoryId) {
        return aRegistration(memberId, siCardNumber, categoryId, Instant.now());
    }

    public static EventRegistration aRegistration(MemberId memberId, SiCardNumber siCardNumber,
                                                  EventCategoryId categoryId, Instant registeredAt) {
        return EventRegistration.reconstruct(UUID.randomUUID(), registeredAt,
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(memberId)
                        .siCardNumber(siCardNumber)
                        .categoryId(categoryId)
                        .build(), false);
    }

    public static EventRegistration aRegistrationWithSharedServices(MemberId memberId, SiCardNumber siCardNumber,
                                                                    boolean wantsSharedTransport,
                                                                    boolean wantsSharedAccommodation) {
        return EventRegistration.reconstruct(UUID.randomUUID(), Instant.now(),
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(memberId)
                        .siCardNumber(siCardNumber)
                        .wantsSharedTransport(wantsSharedTransport)
                        .wantsSharedAccommodation(wantsSharedAccommodation)
                        .build(),
                wantsSharedTransport ? new com.klabis.events.domain.TransportRequest(Instant.now()) : null,
                false, null, false);
    }

    public static EventRegistration aRegistrationRequestingAccommodation(MemberId memberId, Instant requestedAt) {
        return aRegistrationRequestingAccommodation(memberId, requestedAt, null);
    }

    public static EventRegistration aRegistrationRequestingAccommodation(MemberId memberId, Instant requestedAt,
                                                                         com.klabis.events.domain.Excuse excuse) {
        return EventRegistration.reconstruct(UUID.randomUUID(), requestedAt,
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(memberId)
                        .siCardNumber(SiCardNumber.of("123456"))
                        .wantsSharedAccommodation(true)
                        .build(),
                null, false, excuse, false);
    }

    public static EventRegistration aRegistrationRequestingTransport(MemberId memberId, Instant requestedAt) {
        return aRegistrationRequestingTransport(memberId, requestedAt, null);
    }

    public static EventRegistration aRegistrationRequestingTransport(MemberId memberId, Instant requestedAt,
                                                                     com.klabis.events.domain.Excuse excuse) {
        return EventRegistration.reconstruct(UUID.randomUUID(), requestedAt,
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(memberId)
                        .siCardNumber(SiCardNumber.of("123456"))
                        .build(),
                new com.klabis.events.domain.TransportRequest(requestedAt), false, excuse, false);
    }

    public static EventRegistration aRegistrationSeatedInCar(MemberId memberId, Instant requestedAt,
                                                             com.klabis.events.domain.CarId carId) {
        return EventRegistration.reconstruct(UUID.randomUUID(), requestedAt,
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(memberId)
                        .siCardNumber(SiCardNumber.of("123456"))
                        .build(),
                new com.klabis.events.domain.TransportRequest(requestedAt, carId), false, null, false);
    }

    public static void register(Event event, MemberId memberId, SiCardNumber siCardNumber, EventCategoryId categoryId) {
        event.registerMember(memberId, EventRegisterCommandBuilder.builder()
                .siCardNumber(siCardNumber.toString())
                .categoryId(categoryId)
                .build());
    }

    public static Event reconstructed(
            EventId id,
            String name,
            LocalDate eventDate,
            String location,
            String organizer,
            WebsiteUrl websiteUrl,
            LinkedHashSet<MemberId> coordinators,
            EventTypeId eventTypeId,
            RegistrationDeadlines registrationDeadlines,
            EventStatus status,
            String cancellationReason,
            List<EventCategory> categories,
            EventRanking ranking,
            Money baseEntryFee,
            List<EventRegistration> registrations,
            AuditMetadata auditMetadata) {
        return Event.reconstruct(id, name, eventDate, location, organizer, websiteUrl, coordinators, eventTypeId,
                registrationDeadlines, status, cancellationReason, categories, ranking, baseEntryFee,
                TransportOffer.none(), AccommodationOffer.none(), SiPolicy.defaultPolicy(), null, registrations, auditMetadata);
    }

    public Event build() {
        return Event.reconstruct(eventId,
                name,
                eventDate,
                location,
                organizer,
                websiteUrl,
                coordinators,
                eventTypeId,
                registrationDeadlines,
                EventStatus.DRAFT,
                null,
                categories,
                ranking,
                baseEntryFee,
                transportOffer,
                new AccommodationOffer(sharedAccommodationEnabled, accommodationCapacity),
                siPolicy,
                memberInfo,
                registrations,
                cars,
                auditMetadata);
    }

    public Event buildPublished() {
        Event event = build();
        event.publish();
        return event;
    }

    public Event buildFinished() {
        Event event = buildPublished();
        event.finish();
        return event;
    }

    public Event buildCancelled() {
        Event event = build();
        event.cancel();
        return event;
    }
}

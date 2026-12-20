package com.klabis.events.infrastructure.restapi;

import com.klabis.common.mapping.MapstructSpringMapperConfig;
import com.klabis.events.EventCategory;
import com.klabis.events.EventTypeId;
import com.klabis.events.WebsiteUrl;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRanking;
import com.klabis.events.domain.RegistrationDeadlines;
import com.klabis.members.MemberId;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.springframework.core.convert.converter.Converter;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * MapStruct mapper for {@link Event} to {@link EventDto}. Implements Spring's
 * {@code Converter<Event, EventDto>} via {@code MapstructSpringMapperConfig} so it is auto-picked
 * by every {@code @WebMvcTest} slice. Nested/shared mapping steps are declared as methods on this
 * interface (never {@code uses = <OtherMapper>} — see backend-patterns "never uses= on a Converter").
 * {@link EventSummaryDtoConverter} duplicates the shared steps by design for the same reason.
 */
@Mapper(config = MapstructSpringMapperConfig.class)
interface EventDtoConverter extends Converter<Event, EventDto>, EntryFeeDtoMapping {

    @Override
    @Mapping(target = "id", source = "id.value")
    @Mapping(target = "eventTypeId", source = "eventTypeId")
    @Mapping(target = "cancellationReason", source = "cancellationReason")
    @Mapping(target = "deadlines", source = "registrationDeadlines")
    @Mapping(target = "baseEntryFee", source = "baseEntryFee")
    // Assembled by EventController.getEvent after conversion — it carries the auth/status gating
    // that decides whether the summary is shown at all.
    @Mapping(target = "sharedServicesSummary", ignore = true)
    @Mapping(target = "transportMode", source = "transportOffer.mode")
    @Mapping(target = "busCapacity", source = "transportOffer.busCapacity", qualifiedByName = "busPlaces")
    @Mapping(target = "busSubstitutes", source = "transportOffer.busCapacity", qualifiedByName = "busSubstitutes")
    @Mapping(target = "accommodationCapacity", source = ".", qualifiedByName = "accommodationPlaces")
    @Mapping(target = "accommodationSubstitutes", source = ".", qualifiedByName = "accommodationSubstitutes")
    @Mapping(target = "siUsage", source = "siPolicy.usage")
    @Mapping(target = "siRentalAllowed", source = "siPolicy.rentalAllowed")
    EventDto convert(Event event);

    @Named("busPlaces")
    default Integer busPlaces(Capacity capacity) {
        return capacity.placesOrNull();
    }

    @Named("accommodationPlaces")
    default Integer accommodationPlaces(Event event) {
        return event.accommodationOffer().capacity().placesOrNull();
    }

    @Named("accommodationSubstitutes")
    default Integer accommodationSubstitutes(Event event) {
        return event.accommodationOffer().capacity().substitutesOrNull();
    }

    @Named("busSubstitutes")
    default Integer busSubstitutes(Capacity capacity) {
        return capacity.substitutesOrNull();
    }

    default UUID toUuid(MemberId memberId) {
        return memberId == null ? null : memberId.value();
    }

    default UUID unwrapEventTypeId(Optional<EventTypeId> eventTypeId) {
        return eventTypeId.map(EventTypeId::value).orElse(null);
    }

    default String unwrap(Optional<String> value) {
        return value.orElse(null);
    }

    default String toUrl(WebsiteUrl websiteUrl) {
        return websiteUrl == null ? null : websiteUrl.value();
    }

    EventStatus toApiStatus(com.klabis.events.domain.EventStatus status);

    TransportMode toApiTransportMode(com.klabis.events.domain.TransportMode mode);

    @Mapping(target = "id", source = "id.value")
    @Mapping(target = "fee", source = "feeOverride")
    EventCategoryDto toCategoryDto(EventCategory category);

    RankingDto toRankingDto(EventRanking ranking);

    default List<LocalDate> toDeadlineList(RegistrationDeadlines deadlines) {
        if (deadlines == null || deadlines.isEmpty()) {
            return null;
        }
        return Stream.of(
                        deadlines.deadline1().orElse(null),
                        deadlines.deadline2().orElse(null),
                        deadlines.deadline3().orElse(null))
                .filter(d -> d != null)
                .toList();
    }
}

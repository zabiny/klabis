package com.klabis.events.application;

import com.klabis.common.users.UserId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.AllocationStatus;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.Excuse;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.events.domain.Substitutes;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistrationRequestingAccommodation;
import static com.klabis.events.EventTestDataBuilder.aRegistrationWithSharedServices;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("EventAccommodationService Unit Tests")
class EventAccommodationServiceTest {

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    @Mock
    private EventManagementPort eventManagement;

    private final UserId viewer = UserId.newId();
    private EventAccommodationPort service;

    private final MemberId first = new MemberId(UUID.randomUUID());
    private final MemberId second = new MemberId(UUID.randomUUID());
    private final MemberId third = new MemberId(UUID.randomUUID());
    private final MemberId excused = new MemberId(UUID.randomUUID());
    private final MemberId notWanting = new MemberId(UUID.randomUUID());

    @BeforeEach
    void setUp() {
        service = new EventAccommodationService(eventManagement);
    }

    private Event eventWith(boolean offered, Capacity capacity) {
        Event event = EventTestDataBuilder.anEvent()
                .withSharedAccommodationEnabled(offered)
                .withAccommodationCapacity(capacity)
                .addRegistrations(List.of(
                        aRegistrationRequestingAccommodation(second, T0.plusSeconds(60)),
                        aRegistrationRequestingAccommodation(first, T0),
                        aRegistrationRequestingAccommodation(third, T0.plusSeconds(120)),
                        aRegistrationRequestingAccommodation(excused, T0.plusSeconds(30),
                                new Excuse(ExcuseReason.of("Nemoc"), T0)),
                        aRegistrationWithSharedServices(notWanting, SiCardNumber.of("4444"), false, false)))
                .buildPublished();
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        return event;
    }

    @Test
    @DisplayName("lists members who asked for accommodation in bed order with status, without excused and not wanting ones")
    void listsInBedOrder() {
        Event event = eventWith(true, Capacity.limited(1, Substitutes.limited(1)));

        AccommodationOverview overview = service.getAccommodationOverview(event.getId(), viewer);

        assertThat(overview.members()).extracting(EventRegistration::memberId)
                .containsExactly(first, second, third);
        assertThat(overview.allocation().statusOf(overview.members().get(0).id())).contains(AllocationStatus.PLACE);
        assertThat(overview.allocation().statusOf(overview.members().get(1).id())).contains(AllocationStatus.SUBSTITUTE);
        assertThat(overview.allocation().statusOf(overview.members().get(2).id())).contains(AllocationStatus.NONE);
        assertThat(overview.event()).isSameAs(event);
    }

    @Test
    @DisplayName("is not found when the offer is off")
    void notFoundWithoutOffer() {
        Event event = eventWith(false, Capacity.unlimited());

        assertThatThrownBy(() -> service.getAccommodationOverview(event.getId(), viewer))
                .isInstanceOf(EventNotFoundException.class);
    }
}

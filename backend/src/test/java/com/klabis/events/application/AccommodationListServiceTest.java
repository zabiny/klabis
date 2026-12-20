package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.events.domain.Substitutes;
import com.klabis.members.MemberAccommodationDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistrationWithSharedServices;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AccommodationListService Unit Tests")
class AccommodationListServiceTest {

    @Mock
    private EventManagementPort eventManagement;

    @Mock
    private Members members;

    private AccommodationListPort service;

    @BeforeEach
    void setUp() {
        service = new AccommodationListService(eventManagement, members);
    }

    private static EventRegistration registration(MemberId memberId, boolean wantsAccommodation) {
        return aRegistrationWithSharedServices(memberId, SiCardNumber.of("1234"), false, wantsAccommodation);
    }

    private static MemberAccommodationDto memberData(String firstName) {
        return new MemberAccommodationDto(firstName, "Doe", "AB123456", LocalDate.of(2028, 1, 1),
                LocalDate.of(1985, 5, 15), "Main St 1", "Prague", "11000", "CZ");
    }

    private EventId stubEvent(Event event) {
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        return event.getId();
    }

    private static EventTestDataBuilder accommodationEvent() {
        return EventTestDataBuilder.anEvent().withSharedAccommodationEnabled(true);
    }

    @Test
    @DisplayName("returns rows only for registrations wanting shared accommodation, with member data")
    void returnsFilteredRows() {
        MemberId wantsIt = new MemberId(UUID.randomUUID());
        MemberId doesNot = new MemberId(UUID.randomUUID());
        Event event = accommodationEvent()
                .withName("Camp")
                .addRegistrations(List.of(registration(wantsIt, true), registration(doesNot, false)))
                .buildPublished();
        EventId eventId = stubEvent(event);
        MemberAccommodationDto data = memberData("Wants");
        when(members.findAccommodationDataByIds(any())).thenReturn(Map.of(wantsIt, data));

        AccommodationList result = service.getAccommodationList(eventId);

        assertThat(result.eventId()).isEqualTo(eventId.value());
        assertThat(result.eventName()).isEqualTo("Camp");
        assertThat(result.rows()).hasSize(1);
        assertThat(result.rows().getFirst().eventId()).isEqualTo(eventId.value());
        assertThat(result.rows().getFirst().registration().memberId()).isEqualTo(wantsIt);
        assertThat(result.rows().getFirst().memberData()).isEqualTo(data);
    }

    @Test
    @DisplayName("leaves excused registrations out of the rows")
    void leavesExcusedOut() {
        MemberId present = new MemberId(UUID.randomUUID());
        MemberId excused = new MemberId(UUID.randomUUID());
        Event event = accommodationEvent()
                .withDate(LocalDate.now().plusDays(1))
                .withRegistrationDeadline(LocalDate.now().minusDays(1))
                .addRegistrations(List.of(registration(present, true), registration(excused, true)))
                .buildPublished();
        event.excuseRegistration(excused, ExcuseReason.of("Nemoc"), LocalDate.now());
        EventId eventId = stubEvent(event);
        when(members.findAccommodationDataByIds(any())).thenReturn(Map.of(present, memberData("Present")));

        AccommodationList result = service.getAccommodationList(eventId);

        assertThat(result.rows()).extracting(row -> row.registration().memberId()).containsExactly(present);
    }

    @Test
    @DisplayName("registration without member data yields a row with null member data")
    void missingMemberDataYieldsNullMemberData() {
        MemberId unknown = new MemberId(UUID.randomUUID());
        Event event = accommodationEvent().addRegistrations(List.of(registration(unknown, true))).buildPublished();
        EventId eventId = stubEvent(event);
        when(members.findAccommodationDataByIds(any())).thenReturn(Map.of());

        AccommodationList result = service.getAccommodationList(eventId);

        assertThat(result.rows()).hasSize(1);
        assertThat(result.rows().getFirst().memberData()).isNull();
    }

    @Test
    @DisplayName("propagates EventNotFoundException from the event management port")
    void propagatesEventNotFound() {
        EventId eventId = EventId.generate();
        when(eventManagement.getEvent(eventId, false)).thenThrow(new EventNotFoundException(eventId));

        assertThatThrownBy(() -> service.getAccommodationList(eventId)).isInstanceOf(EventNotFoundException.class);
        verifyNoInteractions(members);
    }

    @Test
    @DisplayName("is refused when the event does not offer shared accommodation")
    void refusedWithoutOffer() {
        EventId eventId = stubEvent(EventTestDataBuilder.anEvent().withSharedAccommodationEnabled(false).buildPublished());

        assertThatThrownBy(() -> service.getAccommodationList(eventId))
                .isInstanceOfSatisfying(AccommodationListAccessDeniedException.class,
                        e -> assertThat(e.errorType()).isEqualTo("shared-accommodation-not-offered"));
        verifyNoInteractions(members);
    }

    @Nested
    @DisplayName("with a limited capacity")
    class LimitedCapacity {

        private final Instant base = Instant.parse("2026-01-01T10:00:00Z");
        private final MemberId first = new MemberId(UUID.randomUUID());
        private final MemberId second = new MemberId(UUID.randomUUID());
        private final MemberId third = new MemberId(UUID.randomUUID());
        private final MemberId fourth = new MemberId(UUID.randomUUID());

        private AccommodationList listFor(Capacity capacity, MemberId... askedInOrder) {
            List<EventRegistration> registrations = new java.util.ArrayList<>();
            for (int i = 0; i < askedInOrder.length; i++) {
                registrations.add(EventTestDataBuilder.aRegistrationRequestingAccommodation(
                        askedInOrder[i], base.plusSeconds(i)));
            }
            Event event = accommodationEvent().withAccommodationCapacity(capacity)
                    .addRegistrations(registrations).buildPublished();
            EventId eventId = stubEvent(event);
            when(members.findAccommodationDataByIds(any())).thenReturn(Map.of());
            return service.getAccommodationList(eventId);
        }

        @Test
        @DisplayName("lists beds first, then substitutes marked as substitute, and leaves out members without a place")
        void bedsThenSubstitutes() {
            AccommodationList result = listFor(Capacity.limited(2, Substitutes.limited(1)), third, first, fourth, second);

            assertThat(result.rows()).extracting(row -> row.registration().memberId())
                    .containsExactly(third, first, fourth);
            assertThat(result.rows()).extracting(AccommodationList.AccommodationListRow::substitute)
                    .containsExactly(false, false, true);
        }

        @Test
        @DisplayName("marks nobody as substitute without a capacity")
        void noSubstitutesWithoutCapacity() {
            AccommodationList result = listFor(Capacity.unlimited(), first, second);

            assertThat(result.rows()).extracting(AccommodationList.AccommodationListRow::substitute)
                    .containsExactly(false, false);
        }
    }
}

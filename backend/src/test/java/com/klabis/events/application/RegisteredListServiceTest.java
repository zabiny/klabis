package com.klabis.events.application;

import com.klabis.events.EventCategory;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.EventRegistrationCreateEventRegistrationBuilder;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.ParticipationState;
import com.klabis.events.domain.RegistrationNote;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RegisteredListService Unit Tests")
class RegisteredListServiceTest {

    @Mock
    private EventManagementPort eventManagement;

    @Mock
    private Members members;

    private RegisteredListPort service;

    @BeforeEach
    void setUp() {
        service = new RegisteredListService(eventManagement, members);
    }

    private static MemberDto member(MemberId id, String firstName, String lastName, String registrationNumber) {
        return new MemberDto(id.value(), firstName, lastName, null, registrationNumber, LocalDateTime.now(), null);
    }

    @Test
    @DisplayName("lists every registration, excused included, by name, with participation state and excuse reason")
    void listsEveryRegistrationWithParticipationState() {
        MemberId zeman = new MemberId(UUID.randomUUID());
        MemberId adam = new MemberId(UUID.randomUUID());
        MemberId excused = new MemberId(UUID.randomUUID());
        LocalDate today = LocalDate.now();
        Event event = EventTestDataBuilder.anEvent()
                .withName("Camp")
                .withDate(today)
                .withRegistrationDeadline(today.minusDays(1))
                .addRegistration(aRegistration(zeman, SiCardNumber.of("1111")))
                .addRegistration(aRegistration(adam, SiCardNumber.of("2222")))
                .addRegistration(aRegistration(excused, SiCardNumber.of("3333")))
                .buildPublished();
        event.excuseRegistration(excused, ExcuseReason.of("Nemoc"), today);
        event.markPresence(adam, true, today);
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        when(members.findByIds(any())).thenReturn(Map.of(
                zeman, member(zeman, "Karel", "Zeman", "ZBM0001"),
                adam, member(adam, "Jan", "Adam", "ZBM0002"),
                excused, member(excused, "Eva", "Novotná", "ZBM0003")));

        RegisteredList result = service.getRegisteredList(event.getId());

        assertThat(result.eventId()).isEqualTo(event.getId().value());
        assertThat(result.eventName()).isEqualTo("Camp");
        assertThat(result.rows()).extracting(RegisteredList.Row::lastName, RegisteredList.Row::registrationNumber,
                        RegisteredList.Row::participationState, RegisteredList.Row::excuseReason)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Adam", "ZBM0002", ParticipationState.PRESENT, null),
                        org.assertj.core.groups.Tuple.tuple("Novotná", "ZBM0003", ParticipationState.EXCUSED, "Nemoc"),
                        org.assertj.core.groups.Tuple.tuple("Zeman", "ZBM0001", ParticipationState.ABSENT, null));
    }

    @Test
    @DisplayName("carries category name, SI card, rental flag and internal note")
    void carriesRegistrationDetails() {
        MemberId id = new MemberId(UUID.randomUUID());
        EventCategory category = EventCategory.create("M21");
        EventRegistration registration = EventRegistration.reconstruct(UUID.randomUUID(), Instant.now(),
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(id)
                        .siCardNumber(SiCardNumber.of("8000123"))
                        .categoryId(category.id())
                        .internalNote(RegistrationNote.ofNullable("Odvoz s Petrem"))
                        .build(), false);
        Event event = EventTestDataBuilder.anEvent()
                .withCategories(List.of(category))
                .addRegistration(registration)
                .buildPublished();
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        when(members.findByIds(any())).thenReturn(Map.of(id, member(id, "Jan", "Adam", "ZBM0002")));

        RegisteredList.Row row = service.getRegisteredList(event.getId()).rows().getFirst();

        assertThat(row.category()).isEqualTo("M21");
        assertThat(row.siCardNumber()).isEqualTo("8000123");
        assertThat(row.wantsToRentSi()).isFalse();
        assertThat(row.internalNote()).isEqualTo("Odvoz s Petrem");
        assertThat(row.participationState()).isEqualTo(ParticipationState.ATTENDED_UNRECORDED);
    }

    @Test
    @DisplayName("a registration without category, SI card and note has null for them")
    void missingOptionalValues() {
        MemberId id = new MemberId(UUID.randomUUID());
        EventRegistration registration = EventRegistration.reconstruct(UUID.randomUUID(), Instant.now(),
                EventRegistrationCreateEventRegistrationBuilder.builder()
                        .memberId(id)
                        .wantsToRentSi(true)
                        .build(), false);
        Event event = EventTestDataBuilder.anEvent().addRegistration(registration).buildPublished();
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        when(members.findByIds(any())).thenReturn(Map.of(id, member(id, "Jan", "Adam", "ZBM0002")));

        RegisteredList.Row row = service.getRegisteredList(event.getId()).rows().getFirst();

        assertThat(row.category()).isNull();
        assertThat(row.siCardNumber()).isNull();
        assertThat(row.internalNote()).isNull();
        assertThat(row.wantsToRentSi()).isTrue();
    }
}

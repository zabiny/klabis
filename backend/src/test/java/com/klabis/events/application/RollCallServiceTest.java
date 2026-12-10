package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.ExcuseReason;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RollCallService Unit Tests")
class RollCallServiceTest {

    @Mock
    private EventManagementPort eventManagement;

    @Mock
    private Members members;

    private RollCallPort service;

    @BeforeEach
    void setUp() {
        service = new RollCallService(eventManagement, members);
    }

    private static MemberDto member(MemberId id, String firstName, String lastName) {
        return new MemberDto(id.value(), firstName, lastName, null, null, LocalDateTime.now(), null);
    }

    @Test
    @DisplayName("lists every registered member who is not excused, by name, with effective telephone and presence")
    void listsRegisteredNotExcused() {
        MemberId zeman = new MemberId(UUID.randomUUID());
        MemberId adam = new MemberId(UUID.randomUUID());
        MemberId excused = new MemberId(UUID.randomUUID());
        LocalDate today = LocalDate.now();
        Event event = EventTestDataBuilder.anEvent()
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
                zeman, member(zeman, "Karel", "Zeman"),
                adam, member(adam, "Jan", "Adam")));
        when(members.findEffectiveTelephonesByIds(any())).thenReturn(Map.of(
                zeman, "+420111222333",
                adam, "+420777888999"));

        RollCall result = service.getRollCall(event.getId());

        assertThat(result.eventId()).isEqualTo(event.getId().value());
        assertThat(result.rows()).containsExactly(
                new RollCall.Row(adam, "Jan", "Adam", "+420777888999", true),
                new RollCall.Row(zeman, "Karel", "Zeman", "+420111222333", false));
    }

    @Test
    @DisplayName("a member without a telephone has a null telephone")
    void missingTelephone() {
        MemberId id = new MemberId(UUID.randomUUID());
        Event event = EventTestDataBuilder.anEvent()
                .addRegistration(aRegistration(id, SiCardNumber.of("1111")))
                .buildPublished();
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        when(members.findByIds(any())).thenReturn(Map.of(id, member(id, "Jan", "Adam")));
        when(members.findEffectiveTelephonesByIds(any())).thenReturn(Map.of());

        assertThat(service.getRollCall(event.getId()).rows())
                .containsExactly(new RollCall.Row(id, "Jan", "Adam", null, false));
    }
}

package com.klabis.events.application;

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
import org.springframework.security.access.AccessDeniedException;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistrationWithSharedServices;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("TransportListService Unit Tests")
class TransportListServiceTest {

    @Mock
    private EventManagementPort eventManagement;

    @Mock
    private Members members;

    private TransportListPort service;

    @BeforeEach
    void setUp() {
        service = new TransportListService(eventManagement, members);
    }

    private static MemberDto member(MemberId id, String firstName, String lastName) {
        return new MemberDto(id.value(), firstName, lastName, null, null, LocalDateTime.now(), null);
    }

    @Test
    @DisplayName("lists only members who asked for transport and are not excused, by name, with effective telephone and count")
    void listsOnlyTransportRequestsWithoutExcused() {
        MemberId zeman = new MemberId(UUID.randomUUID());
        MemberId adam = new MemberId(UUID.randomUUID());
        MemberId excused = new MemberId(UUID.randomUUID());
        MemberId noTransport = new MemberId(UUID.randomUUID());
        LocalDate today = LocalDate.now();
        Event event = EventTestDataBuilder.anEvent()
                .withName("Camp")
                .withSharedTransportEnabled(true)
                .withDate(today.plusDays(1))
                .withRegistrationDeadline(today.minusDays(1))
                .addRegistrations(List.of(
                        aRegistrationWithSharedServices(zeman, SiCardNumber.of("1111"), true, false),
                        aRegistrationWithSharedServices(adam, SiCardNumber.of("2222"), true, false),
                        aRegistrationWithSharedServices(excused, SiCardNumber.of("3333"), true, false),
                        aRegistrationWithSharedServices(noTransport, SiCardNumber.of("4444"), false, false)))
                .buildPublished();
        event.excuseRegistration(excused, ExcuseReason.of("Nemoc"), today);
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        when(members.findByIds(any())).thenReturn(Map.of(
                zeman, member(zeman, "Karel", "Zeman"),
                adam, member(adam, "Jan", "Adam")));
        when(members.findEffectiveTelephonesByIds(any())).thenReturn(Map.of(
                zeman, "+420111222333",
                adam, "+420777888999"));

        TransportList result = service.getTransportList(event.getId());

        assertThat(result.eventId()).isEqualTo(event.getId());
        assertThat(result.eventName()).isEqualTo("Camp");
        assertThat(result.count()).isEqualTo(2);
        assertThat(result.rows()).containsExactly(
                new TransportList.Row("Jan", "Adam", "+420777888999"),
                new TransportList.Row("Karel", "Zeman", "+420111222333"));
    }

    @Test
    @DisplayName("a member without a telephone has a null telephone")
    void missingTelephone() {
        MemberId id = new MemberId(UUID.randomUUID());
        Event event = EventTestDataBuilder.anEvent()
                .withSharedTransportEnabled(true)
                .addRegistration(aRegistrationWithSharedServices(id, SiCardNumber.of("1111"), true, false))
                .buildPublished();
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        when(members.findByIds(any())).thenReturn(Map.of(id, member(id, "Jan", "Adam")));
        when(members.findEffectiveTelephonesByIds(any())).thenReturn(Map.of());

        assertThat(service.getTransportList(event.getId()).rows())
                .containsExactly(new TransportList.Row("Jan", "Adam", null));
    }

    @Test
    @DisplayName("is refused when the event does not offer shared transport")
    void refusedWithoutOffer() {
        Event event = EventTestDataBuilder.anEvent().withSharedTransportEnabled(false).buildPublished();
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);

        assertThatThrownBy(() -> service.getTransportList(event.getId()))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(members);
    }
}

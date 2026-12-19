package com.klabis.events.application;

import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.Capacity;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.Excuse;
import com.klabis.events.domain.Substitutes;
import com.klabis.events.domain.TransportMode;
import com.klabis.events.domain.TransportOffer;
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

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.klabis.events.EventTestDataBuilder.aRegistrationRequestingTransport;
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

    private static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    private final MemberId karel = new MemberId(UUID.randomUUID());
    private final MemberId jan = new MemberId(UUID.randomUUID());
    private final MemberId eva = new MemberId(UUID.randomUUID());
    private final MemberId petr = new MemberId(UUID.randomUUID());

    private void stubMembers() {
        when(members.findByIds(any())).thenReturn(Map.of(
                karel, member(karel, "Karel", "Zeman"),
                jan, member(jan, "Jan", "Adam"),
                eva, member(eva, "Eva", "Nová"),
                petr, member(petr, "Petr", "Dlouhý")));
        when(members.findEffectiveTelephonesByIds(any())).thenReturn(Map.of(
                karel, "+420111222333",
                jan, "+420777888999"));
    }

    private Event busEvent(Capacity capacity, EventRegistration... registrations) {
        Event event = EventTestDataBuilder.anEvent()
                .withName("Camp")
                .withTransportOffer(TransportOffer.of(TransportMode.CLUB_BUS, capacity))
                .addRegistrations(List.of(registrations))
                .buildPublished();
        when(eventManagement.getEvent(event.getId(), false)).thenReturn(event);
        return event;
    }

    @Test
    @DisplayName("lists members who asked for transport in the order of requests with effective telephone and count, not excused ones")
    void listsInOrderOfRequestsWithoutExcused() {
        Event event = busEvent(Capacity.unlimited(),
                aRegistrationRequestingTransport(karel, T0.plusSeconds(60)),
                aRegistrationRequestingTransport(jan, T0),
                aRegistrationRequestingTransport(eva, T0.plusSeconds(30), new Excuse(ExcuseReason.of("Nemoc"), T0)),
                aRegistrationWithSharedServices(petr, SiCardNumber.of("4444"), false, false));
        stubMembers();

        TransportList result = service.getTransportList(event.getId());

        assertThat(result.eventId()).isEqualTo(event.getId());
        assertThat(result.eventName()).isEqualTo("Camp");
        assertThat(result.count()).isEqualTo(2);
        assertThat(result.rows()).containsExactly(
                new TransportList.Row("Jan", "Adam", "+420777888999", false),
                new TransportList.Row("Karel", "Zeman", "+420111222333", false));
    }

    @Test
    @DisplayName("lists members with a seat first and substitutes after them, leaves out members without a seat")
    void substitutesAfterSeats() {
        Event event = busEvent(Capacity.limited(2, Substitutes.limited(1)),
                aRegistrationRequestingTransport(petr, T0.plusSeconds(30)),
                aRegistrationRequestingTransport(karel, T0),
                aRegistrationRequestingTransport(eva, T0.plusSeconds(60)),
                aRegistrationRequestingTransport(jan, T0.plusSeconds(20)));
        stubMembers();

        TransportList result = service.getTransportList(event.getId());

        assertThat(result.count()).isEqualTo(2);
        assertThat(result.rows()).containsExactly(
                new TransportList.Row("Karel", "Zeman", "+420111222333", false),
                new TransportList.Row("Jan", "Adam", "+420777888999", false),
                new TransportList.Row("Petr", "Dlouhý", null, true));
    }

    @Test
    @DisplayName("does not list an excused member who would otherwise hold a seat, the next one moves up")
    void excusedDoesNotTakeSeat() {
        Event event = busEvent(Capacity.limited(1, Substitutes.none()),
                aRegistrationRequestingTransport(karel, T0, new Excuse(ExcuseReason.of("Nemoc"), T0)),
                aRegistrationRequestingTransport(jan, T0.plusSeconds(10)));
        stubMembers();

        TransportList result = service.getTransportList(event.getId());

        assertThat(result.rows()).containsExactly(new TransportList.Row("Jan", "Adam", "+420777888999", false));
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
                .containsExactly(new TransportList.Row("Jan", "Adam", null, false));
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

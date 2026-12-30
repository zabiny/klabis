package com.klabis.events.application.sync;

import com.klabis.events.EventCategory;
import com.klabis.events.EventTestDataBuilder;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegisterCommandBuilder;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.OrisRegistrationId;
import com.klabis.events.domain.OrisCategoryNotYetSynchronisedException;
import com.klabis.events.domain.RegistrationNote;
import com.klabis.events.domain.SiCardNumber;
import com.klabis.members.MemberId;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.application.SynchronizationPort;
import com.klabis.sync.domain.ExternalReference;
import com.klabis.sync.domain.ExternalSystem;
import com.klabis.sync.domain.RetryableSyncFailureException;
import com.klabis.sync.domain.SyncEntityType;
import com.klabis.sync.domain.SyncTarget;
import com.klabis.sync.domain.SyncedEntityReference;
import com.klabis.sync.infrastructure.SyncProjectionCodec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("EventRegistrationSynchronization")
class EventRegistrationSynchronizationTest {

    private static final int ORIS_EVENT_ID = 8123;
    private static final int CLUB_USER_ID = 777;

    @Mock
    private EventRepository eventRepository;
    @Mock
    private OrisEventEntrySource orisEventEntrySource;
    @Mock
    private SyncPairingLookup pairingLookup;
    @Mock
    private SynchronizationPort synchronizationPort;

    private EventRegistrationSynchronization adapter;

    private Event event;
    private final MemberId memberId = new MemberId(UUID.randomUUID());

    private String entityId() {
        return event.getId().value() + ":" + memberId.value();
    }

    private static String externalId() {
        return ORIS_EVENT_ID + ":" + CLUB_USER_ID;
    }

    private static OrisEventEntryDataBuilder entry() {
        return OrisEventEntryDataBuilder.builder().categoryOrisId("101").siCard(123456).rentSi(true)
                .note("hello").registeredAt(Instant.parse("2026-03-01T11:00:00Z"));
    }

    @BeforeEach
    void setUp() {
        adapter = new EventRegistrationSynchronization(eventRepository, orisEventEntrySource, pairingLookup,
                synchronizationPort);
        event = EventTestDataBuilder.anEvent()
                .withDate(LocalDate.now().plusDays(30))
                .withCategories(List.of(EventCategory.createFromOris("101", "M21"),
                        EventCategory.createFromOris("102", "W21")))
                .withTransportMode(com.klabis.events.domain.TransportMode.CLUB_BUS)
                .buildPublished();
    }

    private void pairingsResolve() {
        lenient().when(pairingLookup.findByExternalReferences(eq(SyncEntityType.EVENT), eq(ExternalSystem.ORIS), anyList()))
                .thenReturn(List.of(new SyncedEntityReference(
                        new SyncTarget(SyncEntityType.EVENT, event.getId().value().toString()),
                        new ExternalReference(ExternalSystem.ORIS, String.valueOf(ORIS_EVENT_ID)))));
        lenient().when(pairingLookup.findByExternalReferences(eq(SyncEntityType.MEMBER), eq(ExternalSystem.ORIS), anyList()))
                .thenReturn(List.of(new SyncedEntityReference(
                        new SyncTarget(SyncEntityType.MEMBER, memberId.value().toString()),
                        new ExternalReference(ExternalSystem.ORIS, String.valueOf(CLUB_USER_ID)))));
    }

    private OrisEventRegistrationProjection readExternalOf(OrisEventEntryData entry) {
        pairingsResolve();
        when(orisEventEntrySource.entryOf(ORIS_EVENT_ID, CLUB_USER_ID)).thenReturn(Optional.of(entry));
        return (OrisEventRegistrationProjection) adapter.readExternal(externalId());
    }

    @Test
    @DisplayName("declares pull-only-creating capabilities with sensitive data")
    void declaresCapabilities() {
        var capabilities = adapter.capabilities();

        assertThat(adapter.entityType()).isEqualTo(SyncEntityType.EVENT_REGISTRATION);
        assertThat(adapter.system()).isEqualTo(ExternalSystem.ORIS);
        assertThat(capabilities.writesLocal()).isTrue();
        assertThat(capabilities.writesExternal()).isFalse();
        assertThat(capabilities.createsLocal()).isTrue();
        assertThat(capabilities.createsExternal()).isFalse();
        assertThat(capabilities.containsSensitiveData()).isTrue();
        assertThat(adapter.projectionType()).isEqualTo(OrisEventRegistrationProjection.class);
    }

    @Nested
    @DisplayName("readLocal")
    class ReadLocal {

        @Test
        @DisplayName("is absent when the member has no registration")
        void absentWithoutRegistration() {
            when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));

            assertThat(adapter.readLocal(entityId())).isEqualTo(OrisEventRegistrationProjection.absent());
        }

        @Test
        @DisplayName("projects category by ORIS id, SI card, rental and ORIS note, not the internal note")
        void projectsRegistration() {
            event.syncRegistrationFromOris(memberId, new Event.SyncRegistrationFromOris("102",
                    SiCardNumber.of("123456"), true, RegistrationNote.ofNullable("hello"), Instant.now()));
            when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));

            OrisEventRegistrationProjection projection = (OrisEventRegistrationProjection) adapter.readLocal(entityId());

            assertThat(projection.present()).isTrue();
            assertThat(projection.categoryOrisId()).isEqualTo("102");
            assertThat(projection.siCardNumber()).isEqualTo("123456");
            assertThat(projection.wantsToRentSi()).isTrue();
            assertThat(projection.orisNote()).isEqualTo("hello");
        }

        @Test
        @DisplayName("does not change when only the internal note or the shared-service choices change")
        void ignoresInternalNoteAndSharedChoices() {
            event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withCategories(List.of(EventCategory.createFromOris("102", "W21")))
                    .withTransportMode(com.klabis.events.domain.TransportMode.CLUB_BUS)
                    .withSharedAccommodationEnabled(true)
                    .buildPublished();
            event.syncRegistrationFromOris(memberId, new Event.SyncRegistrationFromOris("102",
                    SiCardNumber.of("123456"), true, RegistrationNote.ofNullable("hello"), Instant.now()));
            when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));
            Object before = adapter.readLocal(entityId());
            EventRegistration registration = event.findRegistration(memberId).orElseThrow();

            event.editRegistration(memberId, new Event.EditRegistrationCommand(registration.siCardNumber(),
                    registration.categoryId(), new com.klabis.events.domain.TransportChoice.WantsTransport(), true,
                    RegistrationNote.ofNullable("internal"), registration.orisNote(), registration.wantsToRentSi()));

            EventRegistration edited = event.findRegistration(memberId).orElseThrow();
            assertThat(edited.wantsSharedTransport()).isTrue();
            assertThat(edited.wantsSharedAccommodation()).isTrue();
            assertThat(RegistrationNote.textOrNull(edited.internalNote())).isEqualTo("internal");
            assertThat(adapter.readLocal(entityId())).isEqualTo(before);
        }
    }

    @Nested
    @DisplayName("readExternal")
    class ReadExternal {

        @Test
        @DisplayName("takes the member's entry and carries what createLocal needs")
        void projectsEntry() {
            OrisEventRegistrationProjection projection = readExternalOf(entry().build());

            assertThat(projection.present()).isTrue();
            assertThat(projection.categoryOrisId()).isEqualTo("101");
            assertThat(projection.siCardNumber()).isEqualTo("123456");
            assertThat(projection.wantsToRentSi()).isTrue();
            assertThat(projection.orisNote()).isEqualTo("hello");
            assertThat(projection.orisId()).isEqualTo(new OrisRegistrationId(ORIS_EVENT_ID, CLUB_USER_ID));
            verify(pairingLookup, never()).findByExternalReferences(any(), any(), any());
        }

        @Test
        @DisplayName("carries the ORIS creation time as registeredAt")
        void convertsCreationTime() {
            OrisEventRegistrationProjection projection = readExternalOf(entry().build());

            assertThat(projection.registeredAt()).isEqualTo(Instant.parse("2026-03-01T11:00:00Z"));
        }

        @Test
        @DisplayName("is absent when ORIS lists no entry of that person")
        void absentWithoutEntry() {
            when(orisEventEntrySource.entryOf(ORIS_EVENT_ID, CLUB_USER_ID)).thenReturn(Optional.empty());

            assertThat(adapter.readExternal(externalId())).isEqualTo(OrisEventRegistrationProjection.absent());
        }

        @Test
        @DisplayName("normalises SI 0 to no card")
        void siZero() {
            assertThat(readExternalOf(entry().siCard(0).build()).siCardNumber()).isNull();
        }

        @Test
        @DisplayName("normalises a missing SI to no card")
        void siNull() {
            assertThat(readExternalOf(entry().siCard(null).build()).siCardNumber()).isNull();
        }

        @Test
        @DisplayName("normalises an SI that is not 4-8 digits to no card")
        void siOutOfRange() {
            assertThat(readExternalOf(entry().siCard(123).build()).siCardNumber()).isNull();
            assertThat(readExternalOf(entry().siCard(123456789).build()).siCardNumber()).isNull();
        }

        @Test
        @DisplayName("normalises a blank note to no note and trims")
        void blankNote() {
            assertThat(readExternalOf(entry().note("   ").build()).orisNote()).isNull();
            assertThat(readExternalOf(entry().note("  x  ").build()).orisNote()).isEqualTo("x");
        }

        @Test
        @DisplayName("truncates an over-long note to the 255 characters Klabis stores")
        void longNote() {
            String note = readExternalOf(entry().note("a".repeat(300)).build()).orisNote();

            assertThat(note).hasSize(255);
        }

        @Test
        @DisplayName("wraps a non-OK ORIS answer as retryable")
        void orisErrorIsRetryable() {
            when(orisEventEntrySource.entryOf(ORIS_EVENT_ID, CLUB_USER_ID))
                    .thenThrow(new IllegalStateException("ORIS API returned error response with status ERROR"));

            assertThatThrownBy(() -> adapter.readExternal(externalId()))
                    .isInstanceOf(RetryableSyncFailureException.class);
        }
    }

    @Nested
    @DisplayName("createLocal")
    class CreateLocal {

        @Test
        @DisplayName("registers the member from the ORIS projection and returns the participation id")
        void createsRegistration() {
            OrisEventRegistrationProjection projection = readExternalOf(entry().build());
            when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));

            String id = adapter.createLocal(projection);

            assertThat(id).isEqualTo(entityId());
            verify(eventRepository).save(event);
            EventRegistration registration = event.findRegistration(memberId).orElseThrow();
            assertThat(registration.categoryId()).isEqualTo(event.getCategories().get(0).id());
            assertThat(registration.registeredAt()).isEqualTo(Instant.parse("2026-03-01T11:00:00Z"));
        }

        @Test
        @DisplayName("adopts an existing Klabis registration: ORIS values win, time, internal note and shared choices stay")
        void adoptsExistingRegistration() {
            event.registerMember(memberId, EventRegisterCommandBuilder.builder()
                    .siCardNumber("654321")
                    .categoryId(event.getCategories().get(1).id())
                    .internalNote(RegistrationNote.ofNullable("internal"))
                    .transport(new com.klabis.events.domain.TransportChoice.WantsTransport())
                    .build());
            EventRegistration before = event.findRegistration(memberId).orElseThrow();
            OrisEventRegistrationProjection projection = readExternalOf(entry().build());
            when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));

            String id = adapter.createLocal(projection);

            assertThat(id).isEqualTo(entityId());
            assertThat(event.getRegistrations()).hasSize(1);
            EventRegistration after = event.findRegistration(memberId).orElseThrow();
            assertThat(after.categoryId()).isEqualTo(event.getCategories().get(0).id());
            assertThat(after.siCardNumber()).isEqualTo(SiCardNumber.of("123456"));
            assertThat(after.wantsToRentSi()).isTrue();
            assertThat(RegistrationNote.textOrNull(after.orisNote())).isEqualTo("hello");
            assertThat(after.registeredAt()).isEqualTo(before.registeredAt());
            assertThat(RegistrationNote.textOrNull(after.internalNote())).isEqualTo("internal");
            assertThat(after.wantsSharedTransport()).isTrue();
            assertThat(after.transportRequest()).isEqualTo(before.transportRequest());
            verify(eventRepository).save(event);
        }

        @Test
        @DisplayName("keeps the car a registered passenger is seated in")
        void keepsSeatedPassengerCar() {
            event = EventTestDataBuilder.anEvent()
                    .withDate(LocalDate.now().plusDays(30))
                    .withTransportMode(com.klabis.events.domain.TransportMode.CARPOOL)
                    .withCategories(List.of(EventCategory.createFromOris("101", "M21")))
                    .buildPublished();
            event.registerMember(memberId, EventRegisterCommandBuilder.builder()
                    .siCardNumber("654321").categoryId(event.getCategories().get(0).id())
                    .transport(new com.klabis.events.domain.TransportChoice.WantsTransport()).build());
            com.klabis.events.domain.Car car = event.offerCar(
                    new com.klabis.common.users.UserId(UUID.randomUUID()), new com.klabis.events.domain.CarSeats(2), null);
            event.seatPassenger(car.id(), memberId);
            OrisEventRegistrationProjection projection = readExternalOf(entry().build());
            when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));

            adapter.createLocal(projection);

            assertThat(event.findRegistration(memberId).orElseThrow().transportRequest().orElseThrow().carId())
                    .isEqualTo(car.id());
        }

        @Test
        @DisplayName("is idempotent with the next read: local and external projections hash equal")
        void secondPassIsEqual() {
            OrisEventRegistrationProjection external = readExternalOf(
                    entry().siCard(0).rentSi(false).note("x".repeat(400)).build());
            when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));

            adapter.createLocal(external);
            assertThat(SyncProjectionCodec.hash(adapter.readLocal(entityId())))
                    .isEqualTo(SyncProjectionCodec.hash(external));
        }

        @Test
        @DisplayName("marks the EVENT record dirty and fails retryable when the category is not synchronised yet")
        void unknownCategory() {
            OrisEventRegistrationProjection projection = readExternalOf(entry().categoryOrisId("999").build());
            when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));

            assertThatThrownBy(() -> adapter.createLocal(projection))
                    .isInstanceOf(OrisCategoryNotYetSynchronisedException.class);

            verify(synchronizationPort).markDirty(
                    new SyncTarget(SyncEntityType.EVENT, event.getId().value().toString()));
        }

        @Test
        @DisplayName("lets an optimistic locking failure propagate unchanged")
        void optimisticLock() {
            OrisEventRegistrationProjection projection = readExternalOf(entry().build());
            when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));
            OptimisticLockingFailureException failure = new OptimisticLockingFailureException("stale");
            when(eventRepository.save(any())).thenThrow(failure);

            assertThatThrownBy(() -> adapter.createLocal(projection))
                    .isSameAs(failure);
        }
    }

    @Test
    @DisplayName("applyToLocal for a present projection registers the member")
    void applyToLocalPresent() {
        OrisEventRegistrationProjection projection = readExternalOf(entry().build());
        when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));

        adapter.applyToLocal(entityId(), projection);

        assertThat(event.findRegistration(memberId)).isPresent();
        verify(eventRepository).save(event);
    }

    @Test
    @DisplayName("applyToLocal for an absent projection marks the registration missing in ORIS and keeps it")
    void applyToLocalAbsentMarksMissing() {
        event.syncRegistrationFromOris(memberId, new Event.SyncRegistrationFromOris("102",
                SiCardNumber.of("123456"), true, RegistrationNote.ofNullable("hello"), Instant.now()));
        when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));

        adapter.applyToLocal(entityId(), OrisEventRegistrationProjection.absent());

        assertThat(event.findRegistration(memberId)).get().extracting(EventRegistration::missingInOris).isEqualTo(true);
        verify(eventRepository).save(event);
    }

    @Test
    @DisplayName("a registration marked missing in ORIS reads as absent locally, equal to an absent ORIS entry")
    void markedRegistrationReadsAbsent() {
        event.syncRegistrationFromOris(memberId, new Event.SyncRegistrationFromOris("102",
                SiCardNumber.of("123456"), true, RegistrationNote.ofNullable("hello"), Instant.now()));
        event.markRegistrationMissingInOris(memberId);
        when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));
        when(orisEventEntrySource.entryOf(ORIS_EVENT_ID, CLUB_USER_ID)).thenReturn(Optional.empty());

        assertThat(adapter.readLocal(entityId())).isEqualTo(OrisEventRegistrationProjection.absent());
        assertThat(adapter.readExternal(externalId())).isEqualTo(adapter.readLocal(entityId()));
    }

    @Test
    @DisplayName("applyToExternal is unsupported")
    void applyToExternalUnsupported() {
        assertThatThrownBy(() -> adapter.applyToExternal(externalId(), OrisEventRegistrationProjection.absent()))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}

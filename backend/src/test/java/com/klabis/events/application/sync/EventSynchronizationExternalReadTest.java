package com.klabis.events.application.sync;

import com.klabis.events.DisciplineId;
import com.klabis.events.EventTypeId;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.EventType;
import com.klabis.events.domain.EventTypeRepository;
import com.klabis.events.domain.Money;
import com.klabis.events.application.EventManagementPort;
import com.klabis.sync.application.SyncPairingLookup;
import com.klabis.sync.domain.ExternalReference;
import com.klabis.sync.domain.ExternalSystem;
import com.klabis.sync.domain.SyncEntityType;
import com.klabis.sync.domain.SyncTarget;
import com.klabis.sync.domain.SyncedEntityReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("EventSynchronization — Klabis decisions on ORIS event data")
class EventSynchronizationExternalReadTest {

    private static final int ORIS_ID = 5555;

    @Mock
    private OrisEventSource orisEventSource;

    @Mock
    private EventTypeRepository eventTypeRepository;

    @Mock
    private SyncPairingLookup pairingLookup;

    private EventSynchronization adapter;

    @BeforeEach
    void setUp() {
        adapter = new EventSynchronization(Mockito.mock(EventManagementPort.class), orisEventSource,
                Mockito.mock(EventRepository.class), eventTypeRepository, pairingLookup);
    }

    private static OrisEventDataBuilder data() {
        return OrisEventDataBuilder.builder()
                .orisId(ORIS_ID)
                .name("Race")
                .date(LocalDate.of(2026, 9, 1))
                .place("Forest")
                .websiteUrl("https://oris.ceskyorientak.cz/Zavod?id=" + ORIS_ID)
                .organizer1Abbreviation("OOB")
                .classes(List.of());
    }

    private OrisEventProjection read(OrisEventData data) {
        when(orisEventSource.read(ORIS_ID)).thenReturn(data);
        return (OrisEventProjection) adapter.readExternal(String.valueOf(ORIS_ID));
    }

    private static OrisEventData.EventClass classWithFee(String name, String fee) {
        return new OrisEventData.EventClass(name, name, fee);
    }

    @Nested
    @DisplayName("website URL")
    class WebsiteUrlMapping {

        @Test
        @DisplayName("carries the ORIS event URL and the ORIS id of the event")
        void carriesUrlAndOrisId() {
            OrisEventProjection result = read(data().build());

            assertThat(result.websiteUrl()).isEqualTo("https://oris.ceskyorientak.cz/Zavod?id=" + ORIS_ID);
            assertThat(result.orisId()).isEqualTo(ORIS_ID);
        }
    }

    @Nested
    @DisplayName("organizer resolution")
    class OrganizerResolution {

        @Test
        @DisplayName("should use org2 abbreviation as organizer when org1 abbreviation is blank")
        void shouldFallBackToOrg2WhenOrg1AbbreviationIsBlank() {
            OrisEventProjection result = read(data().organizer1Abbreviation("").organizer2Abbreviation("PRG").build());

            assertThat(result.organizer()).isEqualTo("PRG");
        }

        @Test
        @DisplayName("should use UNKNOWN_ORGANIZER when both org1 and org2 abbreviations are blank")
        void shouldUseUnknownOrganizerWhenBothOrgsAreBlank() {
            OrisEventProjection result = read(data().organizer1Abbreviation(null).organizer2Abbreviation(null).build());

            assertThat(result.organizer()).isEqualTo("---");
        }
    }

    @Test
    @DisplayName("should populate category orisId from ORIS EventClass.id()")
    void shouldPopulateCategoryOrisId() {
        OrisEventProjection result = read(data()
                .classes(List.of(new OrisEventData.EventClass("100", "M21", null))).build());

        assertThat(result.categories()).hasSize(1);
        assertThat(result.categories().get(0).orisId()).isEqualTo("100");
        assertThat(result.categories().get(0).name()).isEqualTo("M21");
    }

    @Test
    @DisplayName("should leave out classes without a name")
    void shouldLeaveOutNamelessClasses() {
        OrisEventProjection result = read(data()
                .classes(List.of(new OrisEventData.EventClass("100", "M21", null),
                        new OrisEventData.EventClass("101", " ", null),
                        new OrisEventData.EventClass("102", null, null))).build());

        assertThat(result.categories()).extracting(OrisEventProjection.Category::orisId).containsExactly("100");
    }

    @Nested
    @DisplayName("RegistrationDeadlines mapping")
    class RegistrationDeadlinesMapping {

        @Test
        @DisplayName("single EntryDate1 → one deadline")
        void shouldMapSingleDeadline() {
            OrisEventProjection result = read(data().entryDate1(LocalDate.of(2026, 5, 15)).build());

            assertThat(result.registrationDeadline1()).isEqualTo(LocalDate.of(2026, 5, 15));
            assertThat(result.registrationDeadline2()).isNull();
            assertThat(result.registrationDeadline3()).isNull();
        }

        @Test
        @DisplayName("EntryDate1+2+3 → three deadlines")
        void shouldMapThreeDeadlines() {
            OrisEventProjection result = read(data()
                    .entryDate1(LocalDate.of(2026, 4, 1))
                    .entryDate2(LocalDate.of(2026, 5, 1))
                    .entryDate3(LocalDate.of(2026, 6, 1)).build());

            assertThat(result.registrationDeadline1()).isEqualTo(LocalDate.of(2026, 4, 1));
            assertThat(result.registrationDeadline2()).isEqualTo(LocalDate.of(2026, 5, 1));
            assertThat(result.registrationDeadline3()).isEqualTo(LocalDate.of(2026, 6, 1));
        }

        @Test
        @DisplayName("should fail loudly when ORIS provides EntryDate1 and EntryDate3 but not EntryDate2")
        void shouldFailWhenDeadline1And3PresentButNot2() {
            OrisEventData bad = data().entryDate1(LocalDate.of(2026, 4, 1)).entryDate3(LocalDate.of(2026, 6, 1)).build();
            when(orisEventSource.read(ORIS_ID)).thenReturn(bad);

            assertThatThrownBy(() -> adapter.readExternal(String.valueOf(ORIS_ID)))
                    .isInstanceOf(com.klabis.common.exceptions.BusinessRuleViolationException.class)
                    .hasMessageContaining("invalid registration deadlines");
        }
    }

    @Nested
    @DisplayName("Ranking mapping from ORIS Level")
    class RankingMapping {

        @Test
        @DisplayName("should map level to EventRanking")
        void shouldMapLevelToRanking() {
            OrisEventProjection result = read(data()
                    .levelId(3).levelShortName("MČR").levelName("Mistrovství ČR").build());

            assertThat(result.rankingLevelId()).isEqualTo(3);
            assertThat(result.rankingShortName()).isEqualTo("MČR");
            assertThat(result.rankingName()).isEqualTo("Mistrovství ČR");
        }

        @Test
        @DisplayName("should set ranking to null when level is null")
        void shouldSetRankingNullWhenLevelNull() {
            assertThat(read(data().build()).rankingLevelId()).isNull();
        }
    }

    @Nested
    @DisplayName("BaseEntryFee derivation from MAX(EventClass.fee)")
    class BaseEntryFeeMapping {

        @Test
        @DisplayName("should derive baseEntryFee as MAX fee across classes")
        void shouldDeriveMaxFeeAcrossClasses() {
            OrisEventProjection result = read(data().currency("CZK").classes(List.of(
                    classWithFee("M21", "250"), classWithFee("W21", "200"), classWithFee("M35", "180"))).build());

            assertThat(result.baseEntryFeeAmount()).isEqualByComparingTo(new BigDecimal("250"));
            assertThat(result.baseEntryFeeCurrency()).isEqualTo("CZK");
        }

        @Test
        @DisplayName("should normalise fee scale like Klabis Money so both sync sides hash equally")
        void shouldNormaliseFeeScaleLikeKlabisMoney() {
            OrisEventProjection result = read(data().currency("CZK")
                    .classes(List.of(classWithFee("M21", "100.00"))).build());

            assertThat(result.baseEntryFeeAmount())
                    .isEqualTo(Money.of(new BigDecimal("100"), Currency.getInstance("CZK")).amount());
        }

        @Test
        @DisplayName("should ignore empty and unparseable fee values")
        void shouldIgnoreEmptyAndUnparseableFees() {
            OrisEventProjection result = read(data().currency("CZK").classes(List.of(
                    classWithFee("M21", "300"), classWithFee("W21", ""), classWithFee("M35", "N/A"))).build());

            assertThat(result.baseEntryFeeAmount()).isEqualByComparingTo(new BigDecimal("300"));
        }

        @Test
        @DisplayName("should return null baseEntryFee when all fees are empty or unparseable")
        void shouldReturnNullBaseEntryFeeWhenNoParseableFees() {
            OrisEventProjection result = read(data().currency("CZK").classes(List.of(
                    classWithFee("M21", ""), classWithFee("W21", "free"))).build());

            assertThat(result.baseEntryFeeAmount()).isNull();
        }

        @Test
        @DisplayName("should return null baseEntryFee when there are no classes")
        void shouldReturnNullBaseEntryFeeWhenNoClasses() {
            assertThat(read(data().classes(null).build()).baseEntryFeeAmount()).isNull();
            assertThat(read(data().classes(List.of()).build()).baseEntryFeeAmount()).isNull();
        }

        @Test
        @DisplayName("should use CZK as default currency when currency is blank")
        void shouldUseCzkAsDefaultWhenCurrencyIsBlank() {
            OrisEventProjection result = read(data().currency("")
                    .classes(List.of(classWithFee("M21", "150"))).build());

            assertThat(result.baseEntryFeeCurrency()).isEqualTo("CZK");
        }

        @Test
        @DisplayName("should use CZK as default currency when currency is invalid")
        void shouldUseCzkAsDefaultWhenCurrencyIsInvalid() {
            OrisEventProjection result = read(data().currency("INVALID")
                    .classes(List.of(classWithFee("M21", "150"))).build());

            assertThat(result.baseEntryFeeCurrency()).isEqualTo("CZK");
        }
    }

    @Nested
    @DisplayName("event type resolution via the paired discipline")
    class EventTypeResolution {

        @Test
        @DisplayName("should resolve eventTypeId when ORIS discipline is paired to a discipline assigned to an event type")
        void shouldResolveEventTypeWhenDisciplineIsPairedAndAssigned() {
            DisciplineId disciplineId = DisciplineId.generate();
            EventTypeId eventTypeId = EventTypeId.generate();
            when(pairingLookup.findByExternalReferences(SyncEntityType.DISCIPLINE, ExternalSystem.ORIS, List.of("3")))
                    .thenReturn(List.of(new SyncedEntityReference(
                            new SyncTarget(SyncEntityType.DISCIPLINE, disciplineId.value().toString()),
                            new ExternalReference(ExternalSystem.ORIS, "3"))));
            when(eventTypeRepository.findByDisciplineId(disciplineId)).thenReturn(Optional.of(
                    EventType.reconstruct(eventTypeId, "Sprint", "#123456", 1, null, Set.of())));

            assertThat(read(data().disciplineId(3).build()).resolvedEventTypeId()).isEqualTo(eventTypeId);
        }

        @Test
        @DisplayName("should resolve no eventTypeId when ORIS discipline has never been paired")
        void shouldResolveNoEventTypeWhenDisciplineIsNotPaired() {
            when(pairingLookup.findByExternalReferences(SyncEntityType.DISCIPLINE, ExternalSystem.ORIS, List.of("99")))
                    .thenReturn(List.of());

            assertThat(read(data().disciplineId(99).build()).resolvedEventTypeId()).isNull();
            Mockito.verifyNoInteractions(eventTypeRepository);
        }

        @Test
        @DisplayName("should resolve no eventTypeId when paired discipline is not assigned to any event type")
        void shouldResolveNoEventTypeWhenPairedDisciplineHasNoEventType() {
            DisciplineId disciplineId = DisciplineId.generate();
            when(pairingLookup.findByExternalReferences(SyncEntityType.DISCIPLINE, ExternalSystem.ORIS, List.of("5")))
                    .thenReturn(List.of(new SyncedEntityReference(
                            new SyncTarget(SyncEntityType.DISCIPLINE, disciplineId.value().toString()),
                            new ExternalReference(ExternalSystem.ORIS, "5"))));
            when(eventTypeRepository.findByDisciplineId(disciplineId)).thenReturn(Optional.empty());

            assertThat(read(data().disciplineId(5).build()).resolvedEventTypeId()).isNull();
        }

        @Test
        @DisplayName("should resolve no eventTypeId when ORIS discipline is null")
        void shouldResolveNoEventTypeWhenDisciplineIsNull() {
            assertThat(read(data().build()).resolvedEventTypeId()).isNull();
            Mockito.verifyNoInteractions(eventTypeRepository, pairingLookup);
        }

        @Test
        @DisplayName("should resolve no eventTypeId when ORIS discipline ID is 0 (missing/invalid)")
        void shouldResolveNoEventTypeWhenDisciplineIdIsZero() {
            assertThat(read(data().disciplineId(0).build()).resolvedEventTypeId()).isNull();
            Mockito.verifyNoInteractions(eventTypeRepository, pairingLookup);
        }
    }
}

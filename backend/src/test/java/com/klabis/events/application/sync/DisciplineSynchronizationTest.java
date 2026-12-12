package com.klabis.events.application.sync;

import com.klabis.events.DisciplineId;
import com.klabis.events.domain.Discipline;
import com.klabis.events.domain.DisciplineNotFoundException;
import com.klabis.events.domain.DisciplineRepository;
import com.klabis.sync.domain.ExternalSystem;
import com.klabis.sync.domain.SyncEntityType;
import com.klabis.sync.domain.SyncProjection;
import com.klabis.sync.infrastructure.SyncProjectionCodec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DisciplineSynchronization")
class DisciplineSynchronizationTest {

    @Mock
    private DisciplineRepository disciplineRepository;

    @Mock
    private OrisDisciplineSource orisDisciplineSource;

    private DisciplineSynchronization adapter;

    private static final UUID DISCIPLINE_UUID = UUID.randomUUID();
    private static final DisciplineId DISCIPLINE_ID = new DisciplineId(DISCIPLINE_UUID);
    private static final String ORIS_ID = "42";

    @BeforeEach
    void setUp() {
        adapter = new DisciplineSynchronization(disciplineRepository, orisDisciplineSource);
    }

    @Test
    @DisplayName("projection hash is pinned: the persisted hash of existing records must not change")
    void projectionHashIsStable() {
        var hash = SyncProjectionCodec.hash(new DisciplineProjection("OB", "Orientační běh"));

        assertThat(hash.value()).isEqualTo("c55100192ab4786b85378beb69b54114b0cf0aa206f9ab6df422963772b8ccc8");
    }

    @Test
    @DisplayName("local and ORIS projections of equal data hash equally")
    void equalDataHashesEqually() {
        Discipline discipline = Discipline.create(new Discipline.CreateDiscipline("OB", "Orientační běh"));
        when(disciplineRepository.findById(any())).thenReturn(Optional.of(discipline));
        when(orisDisciplineSource.read(ORIS_ID)).thenReturn(new DisciplineProjection("OB", "Orientační běh"));

        assertThat(SyncProjectionCodec.hash(adapter.readLocal(DISCIPLINE_UUID.toString())))
                .isEqualTo(SyncProjectionCodec.hash(adapter.readExternal(ORIS_ID)));
    }

    @Test
    @DisplayName("a changed field on either side hashes differently")
    void differentDataHashesDifferently() {
        Discipline discipline = Discipline.create(new Discipline.CreateDiscipline("OB", "Orientační běh"));
        when(disciplineRepository.findById(any())).thenReturn(Optional.of(discipline));
        when(orisDisciplineSource.read(ORIS_ID)).thenReturn(new DisciplineProjection("SP", "Sprint"));

        assertThat(SyncProjectionCodec.hash(adapter.readLocal(DISCIPLINE_UUID.toString())))
                .isNotEqualTo(SyncProjectionCodec.hash(adapter.readExternal(ORIS_ID)));
    }
    @Test
    @DisplayName("declares pull-only-creating capabilities: no outward write, creates the local side, no sensitive data")
    void declaresPullOnlyCreatingCapabilities() {
        var capabilities = adapter.capabilities();

        assertThat(capabilities.readsLocal()).isTrue();
        assertThat(capabilities.readsExternal()).isTrue();
        assertThat(capabilities.writesLocal()).isTrue();
        assertThat(capabilities.writesExternal()).isFalse();
        assertThat(capabilities.createsLocal()).isTrue();
        assertThat(capabilities.createsExternal()).isFalse();
        assertThat(capabilities.containsSensitiveData()).isFalse();
    }

    @Test
    @DisplayName("entityType is DISCIPLINE and system is ORIS")
    void declaresEntityTypeAndSystem() {
        assertThat(adapter.entityType()).isEqualTo(SyncEntityType.DISCIPLINE);
        assertThat(adapter.system()).isEqualTo(ExternalSystem.ORIS);
    }

    @Nested
    @DisplayName("externalVersion()")
    class ExternalVersionMethod {

        @Test
        @DisplayName("is always empty — oris-client offers no cheap version signal, engine falls back to a full read")
        void alwaysEmpty() {
            assertThat(adapter.externalVersion(ORIS_ID)).isEmpty();
        }
    }

    @Nested
    @DisplayName("readExternal()")
    class ReadExternalMethod {

        @Test
        @DisplayName("returns the projection the ORIS source reads")
        void delegatesToOrisSource() {
            DisciplineProjection projection = new DisciplineProjection("OB", "Orientační běh");
            when(orisDisciplineSource.read(ORIS_ID)).thenReturn(projection);

            assertThat(adapter.readExternal(ORIS_ID)).isSameAs(projection);
        }

        @Test
        @DisplayName("propagates DisciplineNotFoundException from the ORIS source")
        void propagatesNotFound() {
            when(orisDisciplineSource.read(ORIS_ID)).thenThrow(new DisciplineNotFoundException(ORIS_ID));

            assertThatThrownBy(() -> adapter.readExternal(ORIS_ID))
                    .isInstanceOf(DisciplineNotFoundException.class);
        }
    }


    @Nested
    @DisplayName("readLocal()")
    class ReadLocalMethod {

        @Test
        @DisplayName("maps the local Discipline read through DisciplineRepository into the canonical projection")
        void mapsDisciplineIntoProjection() {
            Discipline discipline = Discipline.create(new Discipline.CreateDiscipline("OB", "Orientační běh"));
            when(disciplineRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.of(discipline));

            SyncProjection projection = adapter.readLocal(DISCIPLINE_UUID.toString());

            assertThat(projection).isInstanceOf(DisciplineProjection.class);
            assertThat(((DisciplineProjection) projection).code()).isEqualTo("OB");
            assertThat(((DisciplineProjection) projection).name()).isEqualTo("Orientační běh");
        }

        @Test
        @DisplayName("throws DisciplineNotFoundException when the discipline does not exist")
        void throwsWhenDisciplineNotFound() {
            when(disciplineRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adapter.readLocal(DISCIPLINE_UUID.toString()))
                    .isInstanceOf(DisciplineNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("applyToLocal()")
    class ApplyToLocalMethod {

        @Test
        @DisplayName("writes the projection's code/name inward via Discipline.update and saves through DisciplineRepository")
        void writesInwardViaUpdate() {
            Discipline discipline = Discipline.create(new Discipline.CreateDiscipline("OB", "Old name"));
            when(disciplineRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.of(discipline));
            when(disciplineRepository.save(any(Discipline.class))).thenAnswer(inv -> inv.getArgument(0));

            DisciplineProjection incoming = new DisciplineProjection("OB", "New name");

            adapter.applyToLocal(DISCIPLINE_UUID.toString(), incoming);

            assertThat(discipline.getName()).isEqualTo("New name");
            Mockito.verify(disciplineRepository).save(discipline);
        }

        @Test
        @DisplayName("throws DisciplineNotFoundException when the discipline does not exist")
        void throwsWhenDisciplineNotFound() {
            when(disciplineRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.empty());
            DisciplineProjection incoming = new DisciplineProjection("OB", "New name");

            assertThatThrownBy(() -> adapter.applyToLocal(DISCIPLINE_UUID.toString(), incoming))
                    .isInstanceOf(DisciplineNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("createLocal()")
    class CreateLocalMethod {

        @Test
        @DisplayName("builds a Discipline from the projection and returns its identifier")
        void buildsDisciplineFromProjectionAndReturnsId() {
            DisciplineProjection projection = new DisciplineProjection("OB", "Orientační běh");
            org.mockito.ArgumentCaptor<Discipline> savedDisciplineCaptor =
                    org.mockito.ArgumentCaptor.forClass(Discipline.class);
            when(disciplineRepository.save(savedDisciplineCaptor.capture())).thenAnswer(inv -> inv.getArgument(0));

            String entityId = adapter.createLocal(projection);

            Discipline saved = savedDisciplineCaptor.getValue();
            assertThat(entityId).isEqualTo(saved.getId().value().toString());
            assertThat(saved.getCode()).isEqualTo("OB");
            assertThat(saved.getName()).isEqualTo("Orientační běh");
        }
    }

    @Nested
    @DisplayName("applyToExternal()")
    class ApplyToExternalMethod {

        @Test
        @DisplayName("throws — the adapter declares no outward write capability")
        void throwsUnsupported() {
            DisciplineProjection projection = new DisciplineProjection("OB", "Orientační běh");

            assertThatThrownBy(() -> adapter.applyToExternal(ORIS_ID, projection))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }
}

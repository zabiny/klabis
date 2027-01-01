package com.klabis.events.application;

import com.klabis.events.DisciplineId;
import com.klabis.events.EventTypeId;
import com.klabis.events.domain.EventType;
import com.klabis.events.domain.EventTypeRepository;
import com.klabis.events.domain.OrisDisciplineAlreadyMappedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("EventTypeManagementService tests")
class EventTypeManagementServiceTest {

    @Mock
    private EventTypeRepository eventTypeRepository;

    private EventTypeManagementService service;

    @BeforeEach
    void setUp() {
        service = new EventTypeManagementService(eventTypeRepository);
    }

    @Nested
    @DisplayName("createEventType() — orisDisciplineId uniqueness")
    class CreateEventTypeDisciplineValidation {

        @Test
        @DisplayName("should throw OrisDisciplineAlreadyMappedException when discipline ID is mapped to another event type")
        void shouldThrowWhenDisciplineAlreadyMappedToAnotherType() {
            DisciplineId disciplineId = DisciplineId.generate();
            var command = new EventType.CreateEventType("New Type", null, null, Set.of(disciplineId));
            EventType existing = EventType.create(new EventType.CreateEventType("Existing", null, null, Set.of(disciplineId)), 0);

            when(eventTypeRepository.existsByNameIgnoreCase("New Type")).thenReturn(false);
            when(eventTypeRepository.findByDisciplineId(disciplineId)).thenReturn(Optional.of(existing));

            assertThatThrownBy(() -> service.createEventType(command))
                    .isInstanceOf(OrisDisciplineAlreadyMappedException.class);
        }

        @Test
        @DisplayName("should create successfully when no discipline ID conflicts")
        void shouldCreateWhenNoDisciplineConflict() {
            var command = new EventType.CreateEventType("New Type", null, null, Set.of(DisciplineId.generate(), DisciplineId.generate()));

            when(eventTypeRepository.existsByNameIgnoreCase("New Type")).thenReturn(false);
            when(eventTypeRepository.findMaxSortOrder()).thenReturn(0);
            when(eventTypeRepository.findByDisciplineId(any(DisciplineId.class))).thenReturn(Optional.empty());
            when(eventTypeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            service.createEventType(command);

            EventType saved = savedEventType();
            assertThat(saved.getName()).isEqualTo("New Type");
            assertThat(saved.getSortOrder()).isEqualTo(1);
            assertThat(saved.getDisciplineIds()).containsExactlyInAnyOrderElementsOf(command.disciplineIds());
        }
    }

    @Nested
    @DisplayName("updateEventType() — orisDisciplineId uniqueness")
    class UpdateEventTypeDisciplineValidation {

        @Test
        @DisplayName("should throw OrisDisciplineAlreadyMappedException when discipline ID is mapped to a different event type")
        void shouldThrowWhenDisciplineAlreadyMappedToOtherType() {
            EventTypeId targetId = EventTypeId.generate();
            DisciplineId disciplineId = DisciplineId.generate();
            EventType target = EventType.create(new EventType.CreateEventType("Target", null, null, Set.of()), 0);
            EventType other = EventType.create(new EventType.CreateEventType("Other", null, null, Set.of(disciplineId)), 1);

            var command = new EventType.UpdateEventType("Target Updated", null, null, Set.of(disciplineId));

            when(eventTypeRepository.findById(targetId)).thenReturn(Optional.of(target));
            when(eventTypeRepository.findByDisciplineId(disciplineId)).thenReturn(Optional.of(other));

            assertThatThrownBy(() -> service.updateEventType(targetId, command))
                    .isInstanceOf(OrisDisciplineAlreadyMappedException.class);
        }

        @Test
        @DisplayName("should succeed when discipline ID already belongs to the same event type being updated")
        void shouldSucceedWhenDisciplineAlreadyBelongsToSameType() {
            EventTypeId id = EventTypeId.generate();
            DisciplineId disciplineId = DisciplineId.generate();
            EventType eventType = EventType.reconstruct(id, "Type", null, 0, null, Set.of(disciplineId));

            var command = new EventType.UpdateEventType("Type Updated", null, null, Set.of(disciplineId));

            when(eventTypeRepository.findById(id)).thenReturn(Optional.of(eventType));
            when(eventTypeRepository.findByDisciplineId(disciplineId)).thenReturn(Optional.of(eventType));

            service.updateEventType(id, command);

            EventType saved = savedEventType();
            assertThat(saved.getName()).isEqualTo("Type Updated");
            assertThat(saved.getDisciplineIds()).containsExactly(disciplineId);
        }

        @Test
        @DisplayName("should succeed when no discipline ID conflicts on update")
        void shouldSucceedWhenNoDisciplineConflictOnUpdate() {
            EventTypeId id = EventTypeId.generate();
            EventType eventType = EventType.reconstruct(id, "Type", null, 0, null, Set.of());
            DisciplineId disciplineId = DisciplineId.generate();

            var command = new EventType.UpdateEventType("Type", null, null, Set.of(disciplineId));

            when(eventTypeRepository.findById(id)).thenReturn(Optional.of(eventType));
            when(eventTypeRepository.findByDisciplineId(disciplineId)).thenReturn(Optional.empty());

            service.updateEventType(id, command);

            EventType saved = savedEventType();
            assertThat(saved.getName()).isEqualTo("Type");
            assertThat(saved.getDisciplineIds()).containsExactly(disciplineId);
        }
    }

    private EventType savedEventType() {
        ArgumentCaptor<EventType> captor = ArgumentCaptor.forClass(EventType.class);
        verify(eventTypeRepository).save(captor.capture());
        return captor.getValue();
    }
}

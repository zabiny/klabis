package com.klabis.groups.traininggroup.infrastructure.listeners;

import com.klabis.groups.MemberPlacedInTrainingGroupEvent;
import com.klabis.groups.PlacementKind;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.MemberCreatedEvent;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("MemberCreatedListener")
class MemberCreatedListenerTest {

    private static final MemberId TRAINER = new MemberId(UUID.randomUUID());
    private static final MemberId NEW_MEMBER = new MemberId(UUID.randomUUID());

    @Mock
    private TrainingGroupRepository trainingGroupRepository;

    private MemberCreatedListener listenerIn(int year) {
        Clock clock = Clock.fixed(Instant.parse(year + "-03-03T10:00:00Z"), ZoneOffset.UTC);
        return new MemberCreatedListener(trainingGroupRepository, clock);
    }

    private static TrainingGroup group(String name, int minAge, int maxAge) {
        return TrainingGroup.create(new TrainingGroup.CreateTrainingGroup(name, TRAINER, new AgeRange(minAge, maxAge)));
    }

    @Test
    @DisplayName("places the new member into the matching group as REGISTRATION and saves it")
    void placesMemberIntoMatchingGroup() {
        TrainingGroup group = group("Žáci", 10, 12);
        group.clearDomainEvents();
        when(trainingGroupRepository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(group));

        listenerIn(2027).on(new MemberCreatedEvent(NEW_MEMBER, LocalDate.of(2016, 5, 1)));

        assertThat(group.hasMember(NEW_MEMBER)).isTrue();
        assertThat(group.getDomainEvents())
                .filteredOn(MemberPlacedInTrainingGroupEvent.class::isInstance)
                .singleElement()
                .satisfies(event -> assertThat(((MemberPlacedInTrainingGroupEvent) event).kind())
                        .isEqualTo(PlacementKind.REGISTRATION));
        verify(trainingGroupRepository).save(group);
    }

    @Test
    @DisplayName("saves nothing when no group matches the member's age")
    void savesNothingWithoutMatchingGroup() {
        TrainingGroup group = group("Žáci", 10, 12);
        when(trainingGroupRepository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(group));

        listenerIn(2027).on(new MemberCreatedEvent(NEW_MEMBER, LocalDate.of(1990, 5, 1)));

        assertThat(group.hasMember(NEW_MEMBER)).isFalse();
        verify(trainingGroupRepository, never()).save(any());
    }

    @Test
    @DisplayName("takes the year from the injected clock, not from the system date")
    void yearComesFromClock() {
        TrainingGroup group = group("Žáci", 10, 12);
        when(trainingGroupRepository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(group));
        MemberCreatedEvent event = new MemberCreatedEvent(NEW_MEMBER, LocalDate.of(2017, 12, 31));

        listenerIn(2030).on(event);
        verify(trainingGroupRepository, never()).save(any());

        listenerIn(2027).on(event);
        verify(trainingGroupRepository).save(group);
        assertThat(group.hasMember(NEW_MEMBER)).isTrue();
    }

    @Test
    @DisplayName("saves only the matching groups")
    void savesOnlyMatchingGroups() {
        TrainingGroup matching = group("Žáci", 10, 12);
        TrainingGroup other = group("Dorost", 13, 15);
        when(trainingGroupRepository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(matching, other));

        listenerIn(2027).on(new MemberCreatedEvent(NEW_MEMBER, LocalDate.of(2016, 5, 1)));

        verify(trainingGroupRepository).save(matching);
        verify(trainingGroupRepository, never()).save(other);
        assertThat(other.hasMember(NEW_MEMBER)).isFalse();
    }
}

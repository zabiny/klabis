package com.klabis.groups.traininggroup.application;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@FixedApplicationClock("2027-03-03T10:00:00Z")
@DisplayName("TrainingGroupPlacementService")
class TrainingGroupPlacementServiceTest {

    private static final MemberId TRAINER = new MemberId(UUID.randomUUID());
    private static final MemberId CANDIDATE = new MemberId(UUID.randomUUID());
    private static final MemberId NEW_MEMBER = new MemberId(UUID.randomUUID());

    private final InMemoryTrainingGroupRepository groups = new InMemoryTrainingGroupRepository();

    @Mock
    private ActiveMembersByAgeProvider activeMembersByAgeProvider;

    private TrainingGroupPlacementService service;
    private TrainingGroup pupils;
    private TrainingGroup youth;

    @BeforeEach
    void setUp() {
        service = new TrainingGroupPlacementService(groups, activeMembersByAgeProvider, ApplicationClock.asClock());
        pupils = group("Žáci", 10, 12);
        youth = group("Dorost", 13, 15);
        groups.given(pupils, youth);
    }

    private static TrainingGroup group(String name, int minAge, int maxAge) {
        return TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup(name, TRAINER, new AgeRange(minAge, maxAge)));
    }

    @Nested
    @DisplayName("placeNewMember")
    @FixedApplicationClock("2027-03-03T10:00:00Z")
    class PlaceNewMember {

        @Test
        @DisplayName("saves only the group the member was placed into")
        void savesOnlyTheReturnedGroup() {
            service.placeNewMember(NEW_MEMBER, LocalDate.of(2016, 5, 1));

            assertThat(groups.savedGroups()).containsExactly(pupils);
            assertThat(groups.findById(pupils.getId()).orElseThrow().hasMember(NEW_MEMBER)).isTrue();
        }

        @Test
        @DisplayName("saves nothing when nobody is placed")
        void savesNothingWhenNobodyIsPlaced() {
            service.placeNewMember(NEW_MEMBER, LocalDate.of(1990, 5, 1));

            assertThat(groups.savedGroups()).isEmpty();
        }

        @Test
        @DisplayName("takes the year from the application clock, not from the system date")
        void yearComesFromApplicationClock() {
            LocalDate bornAtYearEnd2017 = LocalDate.of(2017, 12, 31);

            ApplicationClock.useSource(Clock.fixed(Instant.parse("2040-03-03T10:00:00Z"), ZoneOffset.UTC));
            service.placeNewMember(NEW_MEMBER, bornAtYearEnd2017);
            assertThat(groups.savedGroups()).isEmpty();

            ApplicationClock.useSource(Clock.fixed(Instant.parse("2027-03-03T10:00:00Z"), ZoneOffset.UTC));
            service.placeNewMember(NEW_MEMBER, bornAtYearEnd2017);
            assertThat(groups.savedGroups()).containsExactly(pupils);
        }
    }

    @Nested
    @DisplayName("placeInitialTrainees")
    @FixedApplicationClock("2027-03-03T10:00:00Z")
    class PlaceInitialTrainees {

        @Test
        @DisplayName("places the members born in the years of the group's age range and saves only that group")
        void placesCandidatesOfTheAgeRange() {
            when(activeMembersByAgeProvider.findActiveMemberIdsBornBetween(2015, 2017))
                    .thenReturn(List.of(CANDIDATE));

            service.placeInitialTrainees(pupils.getId());

            assertThat(groups.savedGroups()).containsExactly(pupils);
            assertThat(groups.findById(pupils.getId()).orElseThrow().getMembers()).extracting(GroupMembership::memberId).containsExactly(CANDIDATE);
        }

        @Test
        @DisplayName("saves nothing when nobody is placed")
        void savesNothingWhenNobodyToPlace() {
            when(activeMembersByAgeProvider.findActiveMemberIdsBornBetween(2015, 2017)).thenReturn(List.of());

            service.placeInitialTrainees(pupils.getId());

            assertThat(groups.savedGroups()).isEmpty();
        }

        @Test
        @DisplayName("skips a group which no longer exists")
        void skipsVanishedGroup() {
            service.placeInitialTrainees(new TrainingGroupId(UUID.randomUUID()));

            verifyNoInteractions(activeMembersByAgeProvider);
            assertThat(groups.savedGroups()).isEmpty();
        }
    }
}

package com.klabis.groups.traininggroup.application;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.common.SecurityContextAuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TestSnapshots;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.groups.domain.GroupMembership;
import com.klabis.common.groups.domain.GroupNotFoundException;
import com.klabis.common.security.JwtParams;
import com.klabis.common.security.KlabisAuthenticationFactory;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.groups.traininggroup.domain.TrainingGroups;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@FixedApplicationClock("2027-03-03T10:00:00Z")
@DisplayName("TrainingGroupViewService")
class TrainingGroupViewServiceTest {

    private static final UUID VIEWER = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final MemberId TRAINER = new MemberId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));
    private static final MemberId TRAINEE = new MemberId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
    private static final MemberId OTHER_TRAINEE = new MemberId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final UserId VIEWER_USER = new UserId(VIEWER);
    private static final TrainingGroupId GROUP_ID = new TrainingGroupId(UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc"));
    private static final TrainingGroupId OTHER_GROUP_ID = new TrainingGroupId(UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd"));

    @Mock
    private TrainingGroupRepository repository;
    @Mock
    private Members members;
    @Mock
    private LegalGuardians legalGuardians;

    private TrainingGroupViewService service;

    @BeforeEach
    void setUp() {
        service = new TrainingGroupViewService(repository, SecurityContextAuthorizationEvaluator.create(), members,
                legalGuardians, ApplicationClock.asClock());
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Set<Authority> overAll, Map<Authority, Set<TargetRef>> overTargets) {
        SecurityContextHolder.getContext().setAuthentication(KlabisAuthenticationFactory.createAuthenticationToken(
                JwtParams.jwtTokenParams("viewer", VIEWER_USER).withMemberId(new MemberId(VIEWER)),
                TestSnapshots.of(overAll, overTargets)));
    }

    private void authenticateAsTrainerOf(TrainingGroupId... groups) {
        authenticateAs(Set.of(), Map.of(Authority.GROUPS_OWNER,
                Set.of(java.util.Arrays.stream(groups).map(g -> TargetRef.group(g.uuid())).toArray(TargetRef[]::new))));
    }

    private static TrainingGroup group(TrainingGroupId id, String name, AgeRange ageRange, Set<MemberId> trainers,
                                       Set<MemberId> trainees) {
        return TrainingGroup.reconstruct(id, name, trainers,
                trainees.stream().map(GroupMembership::of).collect(java.util.stream.Collectors.toSet()),
                ageRange, null);
    }

    private TrainingGroup juniors(MemberId... trainees) {
        return group(GROUP_ID, "Juniors", new AgeRange(10, 18), Set.of(TRAINER), Set.of(trainees));
    }

    private TrainingGroup seniors() {
        return group(OTHER_GROUP_ID, "Seniors", new AgeRange(19, 40), Set.of(new MemberId(VIEWER)), Set.of());
    }

    @Nested
    @DisplayName("list of groups")
    class ListAccess {

        @Test
        @DisplayName("GROUPS:TRAINING lists every group")
        void trainingAuthorityListsAll() {
            authenticateAs(Set.of(Authority.GROUPS_TRAINING), Map.of());
            when(repository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(juniors(), seniors()));

            assertThat(service.listTrainingGroups()).hasSize(2);
            assertThat(service.mayListTrainingGroups()).isTrue();
        }

        @Test
        @DisplayName("GROUPS:TRAINING lists an empty collection when there are no groups")
        void trainingAuthorityListsEmpty() {
            authenticateAs(Set.of(Authority.GROUPS_TRAINING), Map.of());
            when(repository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of());

            assertThat(service.listTrainingGroups()).isEmpty();
        }

        @Test
        @DisplayName("a trainer lists only the groups they train")
        void trainerListsTrainedGroups() {
            authenticateAsTrainerOf(GROUP_ID);
            when(repository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(juniors(), seniors()));
            when(repository.findById(GROUP_ID)).thenReturn(Optional.of(juniors()));

            assertThat(service.listTrainingGroups()).extracting(TrainingGroup::getName)
                    .containsExactly("Juniors");
            assertThat(service.mayListTrainingGroups()).isTrue();
        }

        @Test
        @DisplayName("a holder of GROUPS:OWNER over a group that is not a training group is refused")
        void ownerOfNonTrainingGroupIsRefused() {
            authenticateAsTrainerOf(new TrainingGroupId(UUID.randomUUID()));
            when(repository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(juniors()));
            when(repository.findById(any(TrainingGroupId.class))).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.listTrainingGroups())
                    .isInstanceOf(InsufficientAuthorityException.class)
                    .hasMessage("Required authority: GROUPS:TRAINING or being a trainer of a training group required");
            assertThat(service.mayListTrainingGroups()).isFalse();
        }

        @Test
        @DisplayName("anybody else is refused")
        void otherIsRefused() {
            authenticateAs(Set.of(), Map.of());
            when(repository.findAll(any(TrainingGroupFilter.class))).thenReturn(List.of(juniors()));

            assertThatThrownBy(() -> service.listTrainingGroups())
                    .isInstanceOf(InsufficientAuthorityException.class);
            assertThat(service.mayListTrainingGroups()).isFalse();
        }
    }

    @Nested
    @DisplayName("group detail")
    @FixedApplicationClock("2027-03-03T10:00:00Z")
    class Detail {

        private void stubTrainee(int birthYear) {
            lenient().when(members.findByIds(any())).thenReturn(Map.of(TRAINEE,
                    MemberDtoBuilder.builder().memberId(TRAINEE.uuid()).firstName("Adam").lastName("Dlouhý").build()));
            lenient().when(members.birthDatesOf(any())).thenReturn(Map.of(TRAINEE, LocalDate.of(birthYear, 6, 1)));
        }

        @Test
        @DisplayName("GROUPS:TRAINING gets the full view with trainee names and ages")
        void trainingAuthorityGetsFullView() {
            authenticateAs(Set.of(Authority.GROUPS_TRAINING), Map.of());
            when(repository.findById(GROUP_ID)).thenReturn(Optional.of(juniors(TRAINEE)));
            stubTrainee(2015);

            TrainingGroupDetail detail = service.getTrainingGroupDetail(GROUP_ID, VIEWER_USER, null);

            assertThat(detail.fullView()).isTrue();
            assertThat(detail.hasTrainingAuthority()).isTrue();
            assertThat(detail.trainees()).singleElement().satisfies(t -> {
                assertThat(t.memberId()).isEqualTo(TRAINEE);
                assertThat(t.firstName()).isEqualTo("Adam");
                assertThat(t.lastName()).isEqualTo("Dlouhý");
                assertThat(t.ageThisYear()).isEqualTo(12);
                assertThat(t.outsideAgeRange()).isFalse();
            });
        }

        @Test
        @DisplayName("a trainee outside the age range of the group is marked, with age counted from the application clock")
        void traineeOutsideAgeRangeIsMarked() {
            authenticateAs(Set.of(Authority.GROUPS_TRAINING), Map.of());
            when(repository.findById(GROUP_ID)).thenReturn(Optional.of(juniors(TRAINEE)));
            stubTrainee(2018);

            TrainingGroupDetail detail = service.getTrainingGroupDetail(GROUP_ID, VIEWER_USER, null);

            assertThat(detail.trainees()).singleElement().satisfies(t -> {
                assertThat(t.ageThisYear()).isEqualTo(9);
                assertThat(t.outsideAgeRange()).isTrue();
            });
        }

        @Test
        @DisplayName("a trainee with unknown birth date and name has no age and no name")
        void unknownTraineeData() {
            authenticateAs(Set.of(Authority.GROUPS_TRAINING), Map.of());
            when(repository.findById(GROUP_ID)).thenReturn(Optional.of(juniors(TRAINEE)));
            when(members.findByIds(any())).thenReturn(Map.of());
            when(members.birthDatesOf(any())).thenReturn(Map.of());

            TrainingGroupDetail detail = service.getTrainingGroupDetail(GROUP_ID, VIEWER_USER, null);

            assertThat(detail.trainees()).singleElement().satisfies(t -> {
                assertThat(t.firstName()).isNull();
                assertThat(t.ageThisYear()).isNull();
                assertThat(t.outsideAgeRange()).isNull();
            });
        }

        @Test
        @DisplayName("a trainer of the group gets the full view without GROUPS:TRAINING and without looking up wards")
        void trainerGetsFullView() {
            authenticateAsTrainerOf(GROUP_ID);
            when(repository.findById(GROUP_ID)).thenReturn(Optional.of(juniors(TRAINEE)));
            stubTrainee(2015);

            TrainingGroupDetail detail = service.getTrainingGroupDetail(GROUP_ID, VIEWER_USER, new MemberId(VIEWER));

            assertThat(detail.fullView()).isTrue();
            assertThat(detail.hasTrainingAuthority()).isFalse();
            assertThat(detail.trainees()).hasSize(1);
            verify(legalGuardians, never()).wardsOf(any());
        }

        @Test
        @DisplayName("a trainee gets the limited view")
        void traineeGetsLimitedView() {
            authenticateAs(Set.of(), Map.of());
            when(repository.findById(GROUP_ID)).thenReturn(Optional.of(juniors(new MemberId(VIEWER))));

            TrainingGroupDetail detail = service.getTrainingGroupDetail(GROUP_ID, VIEWER_USER, new MemberId(VIEWER));

            assertThat(detail.fullView()).isFalse();
            assertThat(detail.trainees()).isEmpty();
            verify(legalGuardians, never()).wardsOf(any());
        }

        @Test
        @DisplayName("a legal guardian of a trainee gets the limited view")
        void guardianGetsLimitedView() {
            authenticateAs(Set.of(), Map.of());
            when(repository.findById(GROUP_ID)).thenReturn(Optional.of(juniors(TRAINEE)));
            when(legalGuardians.wardsOf(VIEWER_USER)).thenReturn(Set.of(TRAINEE));

            TrainingGroupDetail detail = service.getTrainingGroupDetail(GROUP_ID, VIEWER_USER, null);

            assertThat(detail.fullView()).isFalse();
            assertThat(detail.trainees()).isEmpty();
        }

        @Test
        @DisplayName("a legal guardian of a member of another group is refused")
        void guardianOfOtherGroupIsRefused() {
            authenticateAs(Set.of(), Map.of());
            when(repository.findById(GROUP_ID)).thenReturn(Optional.of(juniors(OTHER_TRAINEE)));
            when(legalGuardians.wardsOf(VIEWER_USER)).thenReturn(Set.of(TRAINEE));

            assertThatThrownBy(() -> service.getTrainingGroupDetail(GROUP_ID, VIEWER_USER, null))
                    .isInstanceOf(InsufficientAuthorityException.class);
        }

        @Test
        @DisplayName("a trainer of another group who is not in this group is refused")
        void trainerOfAnotherGroupIsRefused() {
            authenticateAsTrainerOf(OTHER_GROUP_ID);
            when(repository.findById(GROUP_ID)).thenReturn(Optional.of(juniors(TRAINEE)));

            assertThatThrownBy(() -> service.getTrainingGroupDetail(GROUP_ID, VIEWER_USER, new MemberId(VIEWER)))
                    .isInstanceOf(InsufficientAuthorityException.class);
        }

        @Test
        @DisplayName("a holder of only MEMBERS:MANAGE who is not in the group is refused")
        void membersManageOnlyIsRefused() {
            authenticateAs(Set.of(Authority.MEMBERS_MANAGE), Map.of());
            when(repository.findById(GROUP_ID)).thenReturn(Optional.of(juniors(TRAINEE)));

            assertThatThrownBy(() -> service.getTrainingGroupDetail(GROUP_ID, VIEWER_USER, new MemberId(VIEWER)))
                    .isInstanceOf(InsufficientAuthorityException.class);
        }

        @Test
        @DisplayName("an unknown group is reported as not found")
        void unknownGroup() {
            authenticateAs(Set.of(Authority.GROUPS_TRAINING), Map.of());
            when(repository.findById(GROUP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getTrainingGroupDetail(GROUP_ID, VIEWER_USER, null))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("move targets")
    class MoveTargets {

        @Test
        @DisplayName("exclude the current group and the groups the trainee trains")
        void excludesCurrentAndTrainedGroups() {
            TrainingGroup current = juniors(TRAINEE);
            TrainingGroup target = group(new TrainingGroupId(UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee")),
                    "Žáci", new AgeRange(10, 12), Set.of(TRAINER), Set.of());
            TrainingGroup trainedByTrainee = group(OTHER_GROUP_ID, "Pulci", new AgeRange(6, 9), Set.of(TRAINEE), Set.of());
            when(repository.findAll(any(TrainingGroupFilter.class)))
                    .thenReturn(List.of(current, target, trainedByTrainee));

            assertThat(service.moveTargets(GROUP_ID, TRAINEE)).containsExactly(target);
        }
    }

    @Nested
    @DisplayName("candidates")
    class Candidates {

        private final List<Members.MemberOption> options =
                List.of(new Members.MemberOption(OTHER_TRAINEE, "Jan Novák (ZBM0001)"));

        @Test
        @DisplayName("trainee candidates leave out this group's trainees and trainers and other groups' trainees")
        void traineeCandidates() {
            TrainingGroup other = group(OTHER_GROUP_ID, "Seniors", new AgeRange(19, 40),
                    Set.of(new MemberId(VIEWER)), Set.of(OTHER_TRAINEE));
            when(repository.loadAll()).thenReturn(TrainingGroups.of(List.of(juniors(TRAINEE), other)));
            when(members.activeMemberOptionsExcluding(Set.of(TRAINER, TRAINEE, OTHER_TRAINEE))).thenReturn(options);

            assertThat(service.listTraineeCandidates(GROUP_ID)).isEqualTo(options);
        }

        @Test
        @DisplayName("trainer candidates leave out the current trainers only")
        void trainerCandidates() {
            when(repository.findById(GROUP_ID)).thenReturn(Optional.of(juniors(TRAINEE)));
            when(members.activeMemberOptionsExcluding(Set.of(TRAINER))).thenReturn(options);

            assertThat(service.listTrainerCandidates(GROUP_ID)).isEqualTo(options);
        }

        @Test
        @DisplayName("trainer candidates fail for a group that does not exist")
        void unknownGroup() {
            when(repository.findById(GROUP_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.listTrainerCandidates(GROUP_ID))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }
}

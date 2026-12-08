package com.klabis.members.legalguardiangroup.infrastructure;

import com.klabis.members.MemberId;
import com.klabis.members.application.NotSoleGuardianGroupException;
import com.klabis.members.legalguardiangroup.LegalGuardianGroupId;
import com.klabis.members.legalguardiangroup.application.InMemoryLegalGuardianGroupRepository;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup.Guardian;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup.Minor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@DisplayName("LegalGuardianCascadeAdapter")
class LegalGuardianCascadeAdapterTest {

    private static final MemberId GUARDIAN = new MemberId(UUID.randomUUID());
    private static final MemberId OTHER_GUARDIAN = new MemberId(UUID.randomUUID());
    private static final MemberId CHILD_A = new MemberId(UUID.randomUUID());
    private static final MemberId CHILD_B = new MemberId(UUID.randomUUID());

    private InMemoryLegalGuardianGroupRepository repository;

    private LegalGuardianCascadeAdapter adapter;

    @BeforeEach
    void setUp() {
        repository = new InMemoryLegalGuardianGroupRepository();
        adapter = new LegalGuardianCascadeAdapter(repository);
    }

    private static LegalGuardianGroup group(Set<MemberId> guardians, MemberId... minors) {
        Set<Guardian> guardianSet = guardians.stream()
                .map(g -> new Guardian(g.toUserId(), "Novák"))
                .collect(java.util.stream.Collectors.toSet());
        LegalGuardianGroup group = LegalGuardianGroup.create(guardianSet, minor(minors[0]));
        for (int i = 1; i < minors.length; i++) {
            group.addMinor(minor(minors[i]));
        }
        return group;
    }

    private static Minor minor(MemberId id) {
        return new Minor(id, LocalDate.now().minusYears(10));
    }

    @Test
    @DisplayName("returns the minors of a group the member is the sole guardian of")
    void returnsMinors() {
        LegalGuardianGroup group = group(Set.of(GUARDIAN), CHILD_A, CHILD_B);
        repository.save(group);

        assertThat(adapter.minorsOfSoleGuardianGroups(GUARDIAN, Set.of(group.getId())))
                .containsExactlyInAnyOrder(CHILD_A, CHILD_B);
    }

    static Stream<Arguments> groupsNotSolelyGuardedByMember() {
        return Stream.of(
                arguments(Named.<Function<InMemoryLegalGuardianGroupRepository, LegalGuardianGroupId>>of(
                        "group with another guardian",
                        repo -> saved(repo, group(Set.of(GUARDIAN, OTHER_GUARDIAN), CHILD_A)))),
                arguments(Named.<Function<InMemoryLegalGuardianGroupRepository, LegalGuardianGroupId>>of(
                        "group of someone else",
                        repo -> saved(repo, group(Set.of(OTHER_GUARDIAN), CHILD_A)))),
                arguments(Named.<Function<InMemoryLegalGuardianGroupRepository, LegalGuardianGroupId>>of(
                        "unknown group",
                        repo -> new LegalGuardianGroupId(UUID.randomUUID()))));
    }

    private static LegalGuardianGroupId saved(InMemoryLegalGuardianGroupRepository repository, LegalGuardianGroup group) {
        repository.save(group);
        return group.getId();
    }

    @ParameterizedTest
    @MethodSource("groupsNotSolelyGuardedByMember")
    void rejectsGroupNotSolelyGuardedByMember(Function<InMemoryLegalGuardianGroupRepository, LegalGuardianGroupId> givenGroup) {
        LegalGuardianGroupId groupId = givenGroup.apply(repository);

        assertThatThrownBy(() -> adapter.minorsOfSoleGuardianGroups(GUARDIAN, Set.of(groupId)))
                .isInstanceOf(NotSoleGuardianGroupException.class);
    }
}

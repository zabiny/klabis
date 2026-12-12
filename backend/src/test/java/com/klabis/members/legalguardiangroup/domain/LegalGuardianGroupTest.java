package com.klabis.members.legalguardiangroup.domain;

import com.klabis.common.groups.domain.MemberAlreadyInGroupException;
import com.klabis.common.groups.domain.MemberNotInGroupException;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import static com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup.Guardian;
import static com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup.Minor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("LegalGuardianGroup domain unit tests")
class LegalGuardianGroupTest {

    private static final Guardian NOVAK = guardian("11111111-1111-1111-1111-111111111111", "Novák");
    private static final Guardian SVOBODOVA = guardian("22222222-2222-2222-2222-222222222222", "Svobodová");
    private static final Guardian DVORAK = guardian("33333333-3333-3333-3333-333333333333", "Dvořák");
    private static final Minor MINOR_A = minor("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final Minor MINOR_B = minor("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");

    private static Guardian guardian(String uuid, String lastName) {
        return new Guardian(new UserId(UUID.fromString(uuid)), lastName);
    }

    private static Minor minor(String uuid) {
        return new Minor(new MemberId(UUID.fromString(uuid)), LocalDate.now().minusYears(10));
    }

    private static LegalGuardianGroup groupWith(Set<Guardian> guardians, Minor... minors) {
        LegalGuardianGroup group = LegalGuardianGroup.create(guardians, minors[0]);
        for (int i = 1; i < minors.length; i++) {
            group.addMinor(minors[i]);
        }
        return group;
    }

    @Nested
    @DisplayName("delegatedAuthorities()")
    class DelegatedAuthorities {

        @Test
        @DisplayName("guardians always hold profile editing, account viewing, event registration and fee type selection over the minors")
        void delegatesProfileEditingFinanceViewAndEventRegistration() {
            LegalGuardianGroup group = LegalGuardianGroup.create(Set.of(NOVAK), MINOR_A);

            assertThat(group.delegatedAuthorities())
                    .containsExactlyInAnyOrder(Authority.MEMBERS_EDIT_PROFILE, Authority.FINANCE_VIEW,
                            Authority.EVENTS_REGISTER_MEMBER, Authority.MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE,
                            Authority.NOTIFICATIONS_MANAGE_SETTINGS);
        }
    }

    @Nested
    @DisplayName("create()")
    class Create {

        @Test
        @DisplayName("guardians become owners and the minor becomes the only member")
        void guardiansAreOwnersAndMinorIsMember() {
            LegalGuardianGroup group = LegalGuardianGroup.create(Set.of(NOVAK, SVOBODOVA), MINOR_A);

            assertThat(group.getId()).isNotNull();
            assertThat(group.getGuardians()).containsExactlyInAnyOrder(NOVAK.userId(), SVOBODOVA.userId());
            assertThat(group.getMinors()).extracting(m -> m.memberId()).containsExactly(MINOR_A.id());
            assertThat(group.hasMember(NOVAK.userId())).isFalse();
        }

        @Test
        @DisplayName("rejects empty set of guardians")
        void rejectsEmptyGuardians() {
            assertThatThrownBy(() -> LegalGuardianGroup.create(Set.of(), MINOR_A))
                    .isInstanceOf(LegalGuardianGroupWithoutGuardianException.class);
        }

        @Test
        @DisplayName("rejects a guardian who is the minor of the same group")
        void rejectsGuardianBeingTheMinor() {
            Guardian sameAsMinor = new Guardian(MINOR_A.id().toUserId(), "Novák");

            assertThatThrownBy(() -> LegalGuardianGroup.create(Set.of(sameAsMinor), MINOR_A))
                    .isInstanceOf(MemberAlreadyInGroupException.class);
        }
    }

    @Nested
    @DisplayName("Minor")
    class MinorValue {

        @ParameterizedTest(name = "member born {0} years and {1} days ago is accepted = {2}")
        @CsvSource({
                "18, 0, false",
                "18, 1, true",
                "10, 0, true"
        })
        @DisplayName("accepts a member only while younger than 18")
        void acceptsOnlyMembersYoungerThan18(int yearsAgo, int extraDays, boolean accepted) {
            LocalDate dateOfBirth = LocalDate.now().minusYears(yearsAgo).plusDays(extraDays);
            MemberId member = new MemberId(UUID.randomUUID());

            if (accepted) {
                assertThat(new Minor(member, dateOfBirth).id()).isEqualTo(member);
            } else {
                assertThatThrownBy(() -> new Minor(member, dateOfBirth))
                        .isInstanceOf(OnlyMinorsAllowedException.class);
            }
        }
    }

    @Nested
    @DisplayName("generated name")
    class GeneratedName {

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource(delimiterString = ";", value = {
                "Svobodová,Novák; Novák a Svobodová",
                "Dvořák,Čapek; Čapek a Dvořák",
                "Novák,Novák; Novák",
                "Svobodová,Novák,Dvořák; Dvořák a Novák a Svobodová"
        })
        @DisplayName("is generated from guardians' surnames, Czech-collated, deduplicated and joined with 'a'")
        void isGeneratedFromSurnames(String surnames, String expectedName) {
            Set<Guardian> guardians = new LinkedHashSet<>();
            String[] lastNames = surnames.split(",");
            for (int i = 0; i < lastNames.length; i++) {
                guardians.add(guardian("00000000-0000-0000-0000-00000000000%d".formatted(i), lastNames[i]));
            }

            LegalGuardianGroup group = LegalGuardianGroup.create(guardians, MINOR_A);

            assertThat(group.getName()).isEqualTo(expectedName);
        }
    }

    @Nested
    @DisplayName("changeGuardians()")
    class ChangeGuardians {

        @Test
        @DisplayName("replaces the guardians and regenerates the name")
        void replacesGuardians() {
            LegalGuardianGroup group = groupWith(Set.of(NOVAK), MINOR_A);

            group.changeGuardians(Set.of(SVOBODOVA, DVORAK));

            assertThat(group.getGuardians()).containsExactlyInAnyOrder(SVOBODOVA.userId(), DVORAK.userId());
            assertThat(group.getName()).isEqualTo("Dvořák a Svobodová");
        }

        @Test
        @DisplayName("keeps a guardian that stays in the set")
        void keepsRetainedGuardian() {
            LegalGuardianGroup group = groupWith(Set.of(NOVAK), MINOR_A);

            group.changeGuardians(Set.of(NOVAK, SVOBODOVA));

            assertThat(group.getGuardians()).containsExactlyInAnyOrder(NOVAK.userId(), SVOBODOVA.userId());
        }

        @Test
        @DisplayName("rejects empty set and leaves the group unchanged")
        void rejectsEmpty() {
            LegalGuardianGroup group = groupWith(Set.of(NOVAK), MINOR_A);

            assertThatThrownBy(() -> group.changeGuardians(Set.of()))
                    .isInstanceOf(LegalGuardianGroupWithoutGuardianException.class);
            assertThat(group.getGuardians()).containsExactly(NOVAK.userId());
        }

        @Test
        @DisplayName("rejects a guardian who is a minor of the group")
        void rejectsMinorAsGuardian() {
            LegalGuardianGroup group = groupWith(Set.of(NOVAK), MINOR_A);
            Guardian minorAsGuardian = new Guardian(MINOR_A.id().toUserId(), "Novák");

            assertThatThrownBy(() -> group.changeGuardians(Set.of(minorAsGuardian)))
                    .isInstanceOf(MemberAlreadyInGroupException.class);
        }
    }

    @Nested
    @DisplayName("minors")
    class Minors {

        @Test
        @DisplayName("addMinor adds another child")
        void addsMinor() {
            LegalGuardianGroup group = groupWith(Set.of(NOVAK), MINOR_A);

            group.addMinor(MINOR_B);

            assertThat(group.getMinors()).extracting(m -> m.memberId())
                    .containsExactlyInAnyOrder(MINOR_A.id(), MINOR_B.id());
        }

        @Test
        @DisplayName("addMinor rejects a child that is already in the group")
        void rejectsDuplicateMinor() {
            LegalGuardianGroup group = groupWith(Set.of(NOVAK), MINOR_A);

            assertThatThrownBy(() -> group.addMinor(MINOR_A)).isInstanceOf(MemberAlreadyInGroupException.class);
        }

        @Test
        @DisplayName("addMinor rejects a guardian of the group")
        void rejectsGuardianAsMinor() {
            LegalGuardianGroup group = groupWith(Set.of(NOVAK), MINOR_A);
            Minor guardianAsMinor = new Minor(new MemberId(NOVAK.userId().uuid()), LocalDate.now().minusYears(5));

            assertThatThrownBy(() -> group.addMinor(guardianAsMinor)).isInstanceOf(MemberAlreadyInGroupException.class);
        }

        @Test
        @DisplayName("removeMinor removes the child")
        void removesMinor() {
            LegalGuardianGroup group = groupWith(Set.of(NOVAK), MINOR_A, MINOR_B);

            group.removeMinor(MINOR_A.id());

            assertThat(group.getMinors()).extracting(m -> m.memberId()).containsExactly(MINOR_B.id());
            assertThat(group.hasMinors()).isTrue();
        }

        @Test
        @DisplayName("removeMinor rejects a child that is not in the group")
        void rejectsRemovingUnknownMinor() {
            LegalGuardianGroup group = groupWith(Set.of(NOVAK), MINOR_A);

            assertThatThrownBy(() -> group.removeMinor(MINOR_B.id())).isInstanceOf(MemberNotInGroupException.class);
        }

        @Test
        @DisplayName("hasMinors is false after the last child is removed")
        void hasNoMinorsAfterRemovingLast() {
            LegalGuardianGroup group = groupWith(Set.of(NOVAK), MINOR_A);

            group.removeMinor(MINOR_A.id());

            assertThat(group.hasMinors()).isFalse();
        }

        @Test
        @DisplayName("takeMinorsFrom moves all children of another group")
        void takesMinorsFromOtherGroup() {
            LegalGuardianGroup target = groupWith(Set.of(NOVAK, SVOBODOVA), MINOR_A);
            LegalGuardianGroup source = groupWith(Set.of(NOVAK), MINOR_B);

            target.takeMinorsFrom(source);

            assertThat(target.getMinors()).extracting(m -> m.memberId())
                    .containsExactlyInAnyOrder(MINOR_A.id(), MINOR_B.id());
            assertThat(source.hasMinors()).isFalse();
        }
    }

    @Nested
    @DisplayName("isLastGuardian()")
    class IsLastGuardian {

        @Test
        @DisplayName("is true only for the sole guardian")
        void soleGuardian() {
            LegalGuardianGroup single = groupWith(Set.of(NOVAK), MINOR_A);
            LegalGuardianGroup pair = groupWith(Set.of(NOVAK, SVOBODOVA), MINOR_A);

            assertThat(single.isLastGuardian(NOVAK.userId())).isTrue();
            assertThat(pair.isLastGuardian(NOVAK.userId())).isFalse();
        }
    }

    @Nested
    @DisplayName("blocksSuspensionOf()")
    class BlocksSuspensionOf {

        @Test
        @DisplayName("is true for the sole guardian of a group with minors")
        void soleGuardianOfMinors() {
            assertThat(groupWith(Set.of(NOVAK), MINOR_A).blocksSuspensionOf(NOVAK.userId())).isTrue();
        }

        @Test
        @DisplayName("is false when another guardian remains")
        void anotherGuardianRemains() {
            assertThat(groupWith(Set.of(NOVAK, SVOBODOVA), MINOR_A).blocksSuspensionOf(NOVAK.userId())).isFalse();
        }

        @Test
        @DisplayName("is false for a guardian of a different group")
        void notAGuardian() {
            assertThat(groupWith(Set.of(SVOBODOVA), MINOR_A).blocksSuspensionOf(NOVAK.userId())).isFalse();
        }

        @Test
        @DisplayName("is false when the group has no minors left")
        void noMinors() {
            LegalGuardianGroup group = groupWith(Set.of(NOVAK), MINOR_A);
            group.removeMinor(MINOR_A.id());

            assertThat(group.blocksSuspensionOf(NOVAK.userId())).isFalse();
        }
    }

    @Test
    @DisplayName("type discriminator is LEGAL_GUARDIAN")
    void discriminator() {
        assertThat(LegalGuardianGroup.TYPE_DISCRIMINATOR).isEqualTo("LEGAL_GUARDIAN");
    }
}

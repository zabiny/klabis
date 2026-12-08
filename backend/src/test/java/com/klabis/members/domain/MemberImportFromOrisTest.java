package com.klabis.members.domain;

import com.klabis.common.exceptions.BusinessRuleViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static com.klabis.members.MemberTestDataBuilder.aMember;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link Member#importFromOris(Member.RegisterMember)}:
 * unlike {@link Member#register(Member.RegisterMember)}, completeness rules are not enforced — a
 * member may be created missing any combination of {@link MissingDataItem} — but the birth-number
 * consistency rule (never allowed for a non-Czech national) still holds, since it is a consistency
 * rule rather than a completeness rule.
 */
@DisplayName("Member.importFromOris")
class MemberImportFromOrisTest {

    @Test
    @DisplayName("creates a member missing every completeness item at once")
    void createsMemberMissingEveryItem() {
        Member member = Member.importFromOris(aMember()
                .withDateOfBirth(LocalDate.now().minusYears(10))
                .withNationality("SK")
                .withEmail((EmailAddress) null)
                .withPhone((PhoneNumber) null)
                .withBirthNumber((BirthNumber) null)
                .toRegisterMemberCommand());

        assertThat(missing(member)).containsExactlyInAnyOrder(
                MissingDataItem.EMAIL, MissingDataItem.PHONE, MissingDataItem.GUARDIAN);
        assertThat(missing(member).isEmpty()).isFalse();
    }

    @Test
    @DisplayName("creates a fully complete member when the ORIS data has everything")
    void createsCompleteMemberWhenDataIsComplete() {
        Member member = Member.importFromOris(aMember()
                .withDateOfBirth(LocalDate.of(1990, 5, 15))
                .withNationality("CZ")
                .withBirthNumber("900515/1234")
                .toRegisterMemberCommand());

        assertThat(missing(member).isEmpty()).isTrue();
    }

    @Test
    @DisplayName("creates a Czech adult without address")
    void createsMemberMissingOnlyAddress() {
        Member member = Member.importFromOris(aMember()
                .withDateOfBirth(LocalDate.of(1990, 5, 15))
                .withNationality("CZ")
                .withBirthNumber("900515/1234")
                .withAddress(null)
                .toRegisterMemberCommand());

        assertThat(member.getAddress()).isNull();
    }

    @Test
    @DisplayName("creates a Czech adult without birth number, which is then the only missing item")
    void createsMemberMissingOnlyBirthNumber() {
        Member member = Member.importFromOris(aMember()
                .withDateOfBirth(LocalDate.of(1990, 5, 15))
                .withNationality("CZ")
                .withBirthNumber((BirthNumber) null)
                .toRegisterMemberCommand());

        assertThat(missing(member)).containsExactly(MissingDataItem.BIRTH_NUMBER);
    }

    @Test
    @DisplayName("flags an imported incomplete minor as data incomplete")
    void flagsIncompleteMinorAsIncomplete() {
        Member member = Member.importFromOris(aMember()
                .withDateOfBirth(LocalDate.now().minusYears(12))
                .withNationality("CZ")
                .withPhone((PhoneNumber) null)
                .withBirthNumber((BirthNumber) null)
                .toRegisterMemberCommand());

        assertThat(member.isDataIncomplete()).isTrue();
        assertThat(missing(member)).containsExactlyInAnyOrder(
                MissingDataItem.GUARDIAN, MissingDataItem.PHONE, MissingDataItem.BIRTH_NUMBER);
    }

    @Test
    @DisplayName("does not flag an imported complete adult as data incomplete")
    void doesNotFlagCompleteAdultAsIncomplete() {
        Member member = Member.importFromOris(aMember()
                .withDateOfBirth(LocalDate.of(1990, 5, 15))
                .withNationality("CZ")
                .withBirthNumber("900515/1234")
                .toRegisterMemberCommand());

        assertThat(member.isDataIncomplete()).isFalse();
    }

    @Test
    @DisplayName("still refuses a birth number for a non-Czech national (consistency rule)")
    void stillRefusesBirthNumberForNonCzechNational() {
        Member.RegisterMember command = aMember()
                .withDateOfBirth(LocalDate.of(1990, 5, 15))
                .withNationality("SK")
                .withBirthNumber("900515/1234")
                .toRegisterMemberCommand();

        assertThatThrownBy(() -> Member.importFromOris(command))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("Birth number is only allowed for Czech nationals");
    }

    private static Set<MissingDataItem> missing(Member member) {
        return MemberCompleteness.missingData(member, GuardianContacts.NONE);
    }
}

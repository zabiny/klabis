package com.klabis.members.application;

import com.klabis.members.MemberId;
import com.klabis.members.domain.Member;
import com.klabis.members.domain.MemberFilter;
import com.klabis.members.domain.MemberRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static com.klabis.members.MemberTestDataBuilder.aMember;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ActiveMembersByAgeProvider")
class ActiveMembersByAgeProviderImplTest {

    @Mock
    private MemberRepository memberRepository;

    @Test
    @DisplayName("returns active members born within the inclusive year range, whatever the day of the year")
    void filtersByBirthYear() {
        Member before = aMember().withDateOfBirth(LocalDate.of(2014, 12, 31)).build();
        Member first = aMember().withDateOfBirth(LocalDate.of(2015, 1, 1)).build();
        Member last = aMember().withDateOfBirth(LocalDate.of(2017, 12, 31)).build();
        Member after = aMember().withDateOfBirth(LocalDate.of(2018, 1, 1)).build();
        when(memberRepository.findAll(MemberFilter.activeOnly())).thenReturn(List.of(before, first, last, after));

        List<MemberId> result = new ActiveMembersByAgeProviderImpl(memberRepository)
                .findActiveMemberIdsBornBetween(2015, 2017);

        assertThat(result).containsExactlyInAnyOrder(first.getId(), last.getId());
    }
}

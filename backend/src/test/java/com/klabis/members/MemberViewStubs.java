package com.klabis.members;

import com.klabis.common.domain.AuditMetadata;
import com.klabis.members.application.EffectiveContact;
import com.klabis.members.application.MemberDetail;
import com.klabis.members.application.MemberListItem;
import com.klabis.members.domain.Member;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.Arrays;
import java.util.Set;

/**
 * Results of the mocked {@code MemberViewPort} for controller tests: the member alone, without a guardian group,
 * missing data or guardian contacts.
 */
public final class MemberViewStubs {

    private MemberViewStubs() {
    }

    public static MemberDetail detailOf(Member member) {
        return new MemberDetail(stored(member), null, Set.of(), EffectiveContact.EMPTY);
    }

    /**
     * Gives the member the version every stored one has, unless the test set its own.
     */
    public static Member stored(Member member) {
        if (member.getVersion() == null) {
            member.updateAuditMetadata(new AuditMetadata(Instant.EPOCH, "test", Instant.EPOCH, "test", 0L));
        }
        return member;
    }

    public static Page<MemberListItem> pageOf(Member... members) {
        return new PageImpl<>(Arrays.stream(members).map(member -> new MemberListItem(member, null)).toList(),
                PageRequest.of(0, 10), members.length);
    }

    public static MemberListItem itemOf(Member member, @Nullable EffectiveContact contact) {
        return new MemberListItem(member, contact);
    }
}

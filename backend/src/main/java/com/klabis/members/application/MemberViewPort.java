package com.klabis.members.application;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@PrimaryPort
public interface MemberViewPort {

    /**
     * Members the acting user may see: without {@code MEMBERS:MANAGE} only active members are listed and the
     * incomplete-data filter is ignored.
     */
    Page<MemberListItem> listMembers(MemberListQuery query, Pageable pageable);

    /**
     * Member detail as seen by the acting user, recording the view of the birth number when {@code access} shows it.
     *
     * @throws MemberNotFoundException if the member does not exist, or is suspended and {@code access} hides suspended members
     */
    MemberDetail getMemberDetail(MemberId memberId, UserId viewedBy, MemberViewAccess access);
}

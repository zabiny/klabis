package com.klabis.notifications.infrastructure.types;

import com.klabis.members.MemberId;
import com.klabis.members.Members;

final class MemberNames {

    private static final String UNKNOWN_MEMBER = "Člen";

    private MemberNames() {
    }

    static String of(Members members, MemberId member) {
        return members.findById(member).map(m -> m.firstName() + " " + m.lastName()).orElse(UNKNOWN_MEMBER);
    }
}

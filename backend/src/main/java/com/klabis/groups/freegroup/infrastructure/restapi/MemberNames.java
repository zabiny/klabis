package com.klabis.groups.freegroup.infrastructure.restapi;

import com.klabis.members.MemberDto;
import org.jspecify.annotations.Nullable;

final class MemberNames {

    private MemberNames() {
    }

    static @Nullable String firstName(@Nullable MemberDto member) {
        return member == null ? null : member.firstName();
    }

    static @Nullable String lastName(@Nullable MemberDto member) {
        return member == null ? null : member.lastName();
    }

    static @Nullable String fullName(@Nullable MemberDto member) {
        return member == null ? null : member.firstName() + " " + member.lastName();
    }
}

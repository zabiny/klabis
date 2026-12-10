package com.klabis.groups.freegroup;

import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.users.Authority;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/**
 * Member bbbbbbbb-... holding only GROUPS:INVITATIONS over group cccccccc-...: a member of a group that delegates
 * inviting, the ids used by the group controller tests.
 */
@Retention(RetentionPolicy.RUNTIME)
@WithKlabisMockUser(memberId = "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",
        targetGrants = @TargetGrant(authority = Authority.GROUPS_INVITATIONS, type = TargetType.GROUP,
                ids = "cccccccc-cccc-cccc-cccc-cccccccccccc"))
public @interface WithGroupInviter {
}

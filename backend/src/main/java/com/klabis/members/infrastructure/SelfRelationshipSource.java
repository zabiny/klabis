package com.klabis.members.infrastructure;

import com.klabis.common.authorization.RelationshipSource;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import com.klabis.members.domain.MemberRepository;
import com.klabis.members.domain.PersonalInformation;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Grants a user permissions over themself, replacing the former hard-wired owner rule. Every user may view their
 * own profile; every user except a minor member may edit it (a minor's data is maintained by guardians and
 * administrators), which also covers a non-member legal guardian's own profile. Notification settings follow the
 * same rule as profile editing. Only a member may register themself for events, and only an adult member chooses
 * their own membership fee type (a minor's is chosen by guardians). Age is evaluated against today, so the edit
 * grant starts on the 18th birthday without any intervention.
 */
@Component
@SecondaryAdapter
class SelfRelationshipSource implements RelationshipSource {

    private final MemberRepository memberRepository;

    SelfRelationshipSource(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    @Override
    public Map<Authority, Set<TargetRef>> grantsOf(UserId userId) {
        Set<TargetRef> self = Set.of(TargetRef.member(userId.uuid()));
        Optional<LocalDate> dateOfBirth = memberRepository.findDateOfBirth(MemberId.fromUserId(userId));
        boolean isMember = dateOfBirth.isPresent();
        boolean minor = dateOfBirth.map(PersonalInformation::isMinor).orElse(false);

        Map<Authority, Set<TargetRef>> grants = new EnumMap<>(Authority.class);
        grants.put(Authority.MEMBERS_VIEW_PROFILE, self);
        if (isMember) {
            grants.put(Authority.EVENTS_REGISTER_MEMBER, self);
        }
        if (!minor) {
            grants.put(Authority.MEMBERS_EDIT_PROFILE, self);
            grants.put(Authority.NOTIFICATIONS_MANAGE_SETTINGS, self);
        }
        if (isMember && !minor) {
            grants.put(Authority.MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE, self);
        }
        return grants;
    }
}

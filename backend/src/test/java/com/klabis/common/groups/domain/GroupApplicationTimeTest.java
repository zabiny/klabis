package com.klabis.common.groups.domain;

import com.klabis.common.FixedApplicationClock;
import com.klabis.common.users.Authority;
import com.klabis.members.MemberId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Membership timestamps describe when a member joined the club's group, so they follow the application time and a
 * test can pin them to a date far away from the real one.
 */
@DisplayName("Group membership application time")
@FixedApplicationClock("2020-05-15T10:00:00Z")
class GroupApplicationTimeTest {

    private static final Instant PINNED_NOW = Instant.parse("2020-05-15T10:00:00Z");
    private static final MemberId OWNER = new MemberId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final MemberId MEMBER = new MemberId(UUID.fromString("33333333-3333-3333-3333-333333333333"));

    @Test
    @DisplayName("stamps joinedAt from the application clock when a member joins a group")
    void stampsJoinedAtFromApplicationClock() {
        TestGroup group = TestGroup.create(OWNER);

        group.addMember(MEMBER);

        assertThat(group.getMembers())
                .singleElement()
                .extracting(GroupMembership::joinedAt)
                .isEqualTo(PINNED_NOW);
    }

    @Test
    @DisplayName("GroupMembership.of() stamps joinedAt from the application clock")
    void groupMembershipFactoryStampsJoinedAtFromApplicationClock() {
        GroupMembership<MemberId> membership = GroupMembership.of(MEMBER);

        assertThat(membership.joinedAt()).isEqualTo(PINNED_NOW);
    }

    private static final class TestGroup extends MemberGroup<TestGroup, MemberId, MemberId> {

        private final MemberId id;

        private TestGroup(MemberId id, String name, Set<MemberId> owners) {
            super(name, owners, Set.of());
            this.id = id;
        }

        private static TestGroup create(MemberId owner) {
            return new TestGroup(new MemberId(UUID.randomUUID()), "Test Group", Set.of(owner));
        }

        @Override
        public MemberId getId() {
            return id;
        }

        @Override
        public Set<Authority> delegatedAuthorities() {
            return Set.of();
        }
    }
}

package com.klabis.common.bootstrap;

import com.klabis.TestApplicationConfiguration;
import com.klabis.common.users.Authority;
import com.klabis.groups.freegroup.application.LedFreeGroups;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles({"test", "example-data"})
@Import(TestApplicationConfiguration.class)
@DisplayName("example-data free group")
class SampleDataFreeGroupTest {

    @Autowired
    Members members;

    @Autowired
    LedFreeGroups ledFreeGroups;

    @Test
    void demoLeaderLeadsGroupDelegatingRegistrations() {
        assertThat(ledFreeGroups.ledBy(member("ZBM9850"), Authority.EVENTS_REGISTER_MEMBER))
                .singleElement()
                .satisfies(group -> {
                    assertThat(group.name()).isEqualTo("Parta na závody");
                    assertThat(group.memberIds()).containsExactlyInAnyOrder(
                            member("ZBM9600"), member("ZBM8700"), member("ZBM0250"));
                });
    }

    private MemberId member(String registrationNumber) {
        return members.findByRegistrationNumber(registrationNumber)
                .map(m -> new MemberId(m.memberId()))
                .orElseThrow();
    }
}

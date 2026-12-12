package com.klabis.members.infrastructure.scheduler;

import com.klabis.common.timetravel.ApplicationTimeAdvanced;
import com.klabis.common.timetravel.domain.TimeOffset;
import com.klabis.members.application.MemberAgeOutPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("MinorAgeOutJob")
class MinorAgeOutJobTest {

    @Mock
    private MemberAgeOutPort memberAgeOutPort;

    @Test
    @DisplayName("should delegate to MemberAgeOutPort")
    void shouldDelegateToPort() {
        new MinorAgeOutJob(memberAgeOutPort).processMembersComingOfAge();

        verify(memberAgeOutPort).processMembersComingOfAge();
    }

    @Test
    @DisplayName("should run the job when application time advances")
    void shouldRunOnTimeAdvanced() {
        new MinorAgeOutJob(memberAgeOutPort).on(new ApplicationTimeAdvanced(LocalDate.now(), TimeOffset.none()));

        verify(memberAgeOutPort).processMembersComingOfAge();
    }
}

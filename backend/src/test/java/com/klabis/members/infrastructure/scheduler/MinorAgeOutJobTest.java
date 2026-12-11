package com.klabis.members.infrastructure.scheduler;

import com.klabis.members.application.MemberAgeOutPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("MinorAgeOutJob")
class MinorAgeOutJobTest {

    private static final LocalDate TODAY = LocalDate.of(2025, 2, 1);

    @Mock
    private MemberAgeOutPort memberAgeOutPort;

    private MinorAgeOutJob job;

    @BeforeEach
    void setUp() {
        job = new MinorAgeOutJob(memberAgeOutPort,
                Clock.fixed(Instant.parse("2025-02-01T23:30:00Z"), ZoneOffset.UTC));
    }

    @Test
    @DisplayName("should delegate to MemberAgeOutPort with the clock's date when called without parameters")
    void shouldDelegateToPortWithClockDate() {
        job.processMembersComingOfAge();

        verify(memberAgeOutPort).processMembersComingOfAge(TODAY);
    }

    @Test
    @DisplayName("should delegate to MemberAgeOutPort with the given date")
    void shouldDelegateToPortWithGivenDate() {
        LocalDate date = LocalDate.of(2025, 3, 15);

        job.processMembersComingOfAge(date);

        verify(memberAgeOutPort).processMembersComingOfAge(date);
    }
}

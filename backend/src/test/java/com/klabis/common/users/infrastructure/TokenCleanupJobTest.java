package com.klabis.common.users.infrastructure;

import com.klabis.common.scheduling.ScheduledJob;
import com.klabis.common.users.application.PasswordSetupService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("TokenCleanupJob")
class TokenCleanupJobTest {

    @Mock
    private PasswordSetupService passwordSetupService;

    @Test
    @DisplayName("deletes expired tokens through PasswordSetupService and returns their count")
    void deletesExpiredTokens() {
        when(passwordSetupService.cleanupExpiredTokens()).thenReturn(3);

        assertThat(new TokenCleanupJob(passwordSetupService).cleanupExpiredTokens()).isEqualTo(3);
    }

    @Test
    @DisplayName("passes a failure on, so that the job run is recorded as failed")
    void propagatesFailure() {
        when(passwordSetupService.cleanupExpiredTokens()).thenThrow(new IllegalStateException("db down"));

        assertThatThrownBy(() -> new TokenCleanupJob(passwordSetupService).cleanupExpiredTokens())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("is the scheduled job 'password-token-cleanup' with a configurable schedule")
    void isScheduledJobWithConfigurableSchedule() throws NoSuchMethodException {
        ScheduledJob job = TokenCleanupJob.class.getDeclaredMethod("cleanupExpiredTokens")
                .getAnnotation(ScheduledJob.class);

        assertThat(job.id()).isEqualTo("password-token-cleanup");
        assertThat(job.cron()).isEqualTo("${klabis.users.token-cleanup-cron}");
    }
}

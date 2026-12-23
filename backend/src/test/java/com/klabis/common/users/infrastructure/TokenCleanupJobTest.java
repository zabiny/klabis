package com.klabis.common.users.infrastructure;

import com.klabis.common.users.application.PasswordSetupService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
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
}

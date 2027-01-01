package com.klabis.common.users.application;

import com.klabis.common.users.UserId;
import com.klabis.common.users.domain.AccountStatus;
import com.klabis.common.users.domain.IncorrectCurrentPasswordException;
import com.klabis.common.users.domain.PasswordValidationException;
import com.klabis.common.users.domain.User;
import com.klabis.common.users.domain.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("PasswordChangeService")
class PasswordChangeServiceTest {

    private static final UserId USER_ID = new UserId(UUID.randomUUID());
    private static final String CURRENT_PASSWORD = "Current$Pass1!word";
    private static final String NEW_PASSWORD = "NewSecure!Pass1word";

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final PasswordChangeService service =
            new PasswordChangeService(userRepository, passwordEncoder, new PasswordComplexityValidator());

    @BeforeEach
    void setUp() {
        User user = User.reconstruct(USER_ID, "ZBM8300", passwordEncoder.encode(CURRENT_PASSWORD), AccountStatus.ACTIVE);
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
    }

    @Test
    @DisplayName("should save the hash of the new password")
    void shouldSaveHashOfNewPassword() {
        service.changePassword(command(CURRENT_PASSWORD, NEW_PASSWORD));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo(USER_ID);
        assertThat(passwordEncoder.matches(NEW_PASSWORD, saved.getValue().getPasswordHash())).isTrue();
    }

    @Test
    @DisplayName("should save nothing when the current password is wrong")
    void shouldSaveNothingWhenCurrentPasswordIsWrong() {
        assertThatThrownBy(() -> service.changePassword(command("WrongPassword1!", NEW_PASSWORD)))
                .isInstanceOf(IncorrectCurrentPasswordException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("should save nothing when the new password fails the complexity rules")
    void shouldSaveNothingWhenNewPasswordIsWeak() {
        assertThatThrownBy(() -> service.changePassword(command(CURRENT_PASSWORD, "Short1!")))
                .isInstanceOf(PasswordValidationException.class);

        verify(userRepository, never()).save(any());
    }

    private static PasswordChangePort.ChangePasswordCommand command(String currentPassword, String newPassword) {
        return new PasswordChangePort.ChangePasswordCommand(USER_ID, currentPassword, newPassword);
    }
}

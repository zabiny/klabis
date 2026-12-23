package com.klabis.common.users.application;

import com.klabis.common.email.EmailMessage;
import com.klabis.common.users.domain.*;
import com.klabis.common.users.testdata.UserTestDataBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@DisplayName("PasswordSetupService tests")
class PasswordSetupServiceTest extends PasswordSetupServiceTestBase {

    private PasswordSetupService passwordSetupService;

    @BeforeEach
    void setUp() {
        passwordSetupService = createService();
    }

    @Nested
    @DisplayName("generateToken() tests")
    class GenerateTokenTests {

        @Test
        @DisplayName("should generate token for pending activation user")
        void shouldGenerateTokenForPendingActivationUser() {
            // Given
            User user = createPendingUser();
            when(tokenRepository.save(any(PasswordSetupToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

            // When
            GeneratedTokenResult result = passwordSetupService.generateToken(user);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.token()).isNotNull();
            assertThat(result.plainToken()).isNotBlank();
            assertThat(result.token().getUserId()).isEqualTo(user.getId());
            assertThat(result.token().isValid()).isTrue();
            assertThat(result.token().getPlainText()).isEqualTo(result.plainToken());

            verify(tokenRepository).invalidateAllForUser(user.getId());
            verify(tokenRepository).save(any(PasswordSetupToken.class));
        }

        @Test
        @DisplayName("should invalidate existing tokens before generating new one")
        void shouldInvalidateExistingTokensBeforeGeneratingNewOne() {
            // Given
            User user = createPendingUser();
            when(tokenRepository.save(any(PasswordSetupToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

            // When
            passwordSetupService.generateToken(user);

            // Then
            verify(tokenRepository).invalidateAllForUser(user.getId());
        }

        @Test
        @DisplayName("should reject null user")
        void shouldRejectNullUser() {
            assertThatThrownBy(() -> passwordSetupService.generateToken(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("User is required");
        }

        @Test
        @DisplayName("should reject user that is already active")
        void shouldRejectUserThatIsAlreadyActive() {
            // Given
            User activeUser = UserTestDataBuilder.aMemberUser().build();

            // When/Then
            assertThatThrownBy(() -> passwordSetupService.generateToken(activeUser))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("User must be in PENDING_ACTIVATION status");
        }

    }

    @Nested
    @DisplayName("sendPasswordSetupEmail() tests")
    class SendPasswordSetupEmailTests {

        @Test
        @DisplayName("should send password setup email")
        void shouldSendPasswordSetupEmail() {
            // Given
            String firstName = "John";
            String email = "john.doe@example.com";
            String plainToken = UUID.randomUUID().toString();
            String expectedUrl = "https://localhost:8443/password-setup?token=" + plainToken;

            when(templateRenderer.renderHtml(any(), any())).thenReturn("<html>email body</html>");
            when(templateRenderer.renderText(any(), any())).thenReturn("text body");

            // When
            passwordSetupService.sendPasswordSetupEmail(firstName, email, plainToken);

            // Then
            ArgumentCaptor<EmailMessage> messageCaptor = ArgumentCaptor.forClass(EmailMessage.class);
            verify(emailService).send(messageCaptor.capture());

            EmailMessage capturedMessage = messageCaptor.getValue();
            assertThat(capturedMessage.to()).isEqualTo(email);
            assertThat(capturedMessage.subject()).contains("Set Your Password");
            assertThat(capturedMessage.htmlBody()).isEqualTo("<html>email body</html>");
            assertThat(capturedMessage.textBody()).isEqualTo("text body");

            // Verify template renderer was called with correct variables
            verify(templateRenderer).renderHtml(any(), argThat(vars -> {
                return firstName.equals(vars.get("firstName")) &&
                       expectedUrl.equals(vars.get("setupUrl")) &&
                       Integer.valueOf(4).equals(vars.get("expirationHours")) &&
                       "Klabis".equals(vars.get("clubName"));
            }));
        }

        @Test
        @DisplayName("should include setup link in email")
        void shouldIncludeSetupLinkInEmail() {
            // Given
            String firstName = "John";
            String email = "john.doe@example.com";
            String plainToken = "test-token-123";
            String expectedUrl = "https://localhost:8443/password-setup?token=" + plainToken;

            when(templateRenderer.renderHtml(any(), any())).thenReturn("<html>" + expectedUrl + "</html>");
            when(templateRenderer.renderText(any(), any())).thenReturn(expectedUrl);

            // When
            passwordSetupService.sendPasswordSetupEmail(firstName, email, plainToken);

            // Then
            ArgumentCaptor<EmailMessage> messageCaptor = ArgumentCaptor.forClass(EmailMessage.class);
            verify(emailService).send(messageCaptor.capture());

            EmailMessage capturedMessage = messageCaptor.getValue();
            assertThat(capturedMessage.htmlBody()).contains(expectedUrl);
            assertThat(capturedMessage.textBody()).contains(expectedUrl);

            // Verify template renderer was called with the setup URL
            verify(templateRenderer).renderHtml(any(), argThat(vars -> {
                return expectedUrl.equals(vars.get("setupUrl"));
            }));
        }
    }

    @Nested
    @DisplayName("validateToken() tests")
    class ValidateTokenTests {

        @Test
        @DisplayName("should validate valid token")
        void shouldValidateValidToken() {
            // Given
            String plainToken = "valid-token-123";
            TokenHash tokenHash = TokenHash.hash(plainToken);
            User user = createPendingUser();
            PasswordSetupToken token = PasswordSetupToken.generateFor(user.getId(), Duration.ofHours(4));

            when(tokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(token));
            when(userRepository.findById(token.getUserId())).thenReturn(Optional.of(user));

            // When
            PasswordSetupToken result = passwordSetupService.validateToken(plainToken);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.isValid()).isTrue();
            assertThat(result.getExpiresAt()).isNotNull();
            assertThat(result.getExpiresAt()).isAfter(Instant.now());
        }

        @Test
        @DisplayName("should reject invalid token")
        void shouldRejectInvalidToken() {
            // Given
            String plainToken = "invalid-token";
            TokenHash tokenHash = TokenHash.hash(plainToken);

            when(tokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> passwordSetupService.validateToken(plainToken))
                    .isInstanceOf(TokenValidationException.class)
                    .hasMessage("Invalid token");
        }

        @Test
        @DisplayName("should reject expired token")
        void shouldRejectExpiredToken() {
            // Given
            String plainToken = "expired-token";
            TokenHash tokenHash = TokenHash.hash(plainToken);
            User user = createPendingUser();
            PasswordSetupToken token = PasswordSetupToken.generateFor(user.getId(),
                    Duration.ofMillis(1)); // Very short expiry
            // Wait for token to expire
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            when(tokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(token));

            // When/Then
            assertThatThrownBy(() -> passwordSetupService.validateToken(plainToken))
                    .isInstanceOf(TokenValidationException.class)
                    .hasMessage("Token has expired");
        }

        @Test
        @DisplayName("should reject used token")
        void shouldRejectUsedToken() {
            // Given
            String plainToken = "used-token";
            TokenHash tokenHash = TokenHash.hash(plainToken);
            User user = createPendingUser();
            PasswordSetupToken token = PasswordSetupToken.generateFor(user.getId(), Duration.ofHours(4));
            token.markAsUsed("192.168.1.1");

            when(tokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(token));

            // When/Then
            assertThatThrownBy(() -> passwordSetupService.validateToken(plainToken))
                    .isInstanceOf(TokenValidationException.class)
                    .hasMessage("Token has already been used");
        }

        @Test
        @DisplayName("should reject token when user not found")
        void shouldRejectTokenWhenUserNotFound() {
            // Given
            String plainToken = "valid-token";
            TokenHash tokenHash = TokenHash.hash(plainToken);
            User user = createPendingUser();
            PasswordSetupToken token = PasswordSetupToken.generateFor(user.getId(), Duration.ofHours(4));

            when(tokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(token));
            when(userRepository.findById(token.getUserId())).thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> passwordSetupService.validateToken(plainToken))
                    .isInstanceOf(TokenValidationException.class)
                    .hasMessage("User not found");
        }

        @Test
        @DisplayName("should reject token when user is not pending activation")
        void shouldRejectTokenWhenUserIsNotPendingActivation() {
            // Given
            String plainToken = "valid-token";
            TokenHash tokenHash = TokenHash.hash(plainToken);
            User activeUser = UserTestDataBuilder.aMemberUser().build();
            PasswordSetupToken token = PasswordSetupToken.generateFor(activeUser.getId(), Duration.ofHours(4));

            when(tokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(token));
            when(userRepository.findById(token.getUserId())).thenReturn(Optional.of(activeUser));

            // When/Then
            assertThatThrownBy(() -> passwordSetupService.validateToken(plainToken))
                    .isInstanceOf(TokenValidationException.class)
                    .hasMessage("Account is not in pending activation status");
        }
    }

    @Nested
    @DisplayName("completePasswordSetup() tests")
    class CompletePasswordSetupTests {

        @Test
        @DisplayName("should complete password setup successfully")
        void shouldCompletePasswordSetupSuccessfully() {
            // Given
            String plainToken = "valid-token";
            String password = "SecurePassword123!";
            String ipAddress = "192.168.1.1";
            TokenHash tokenHash = TokenHash.hash(plainToken);
            User pendingUser = createPendingUser();
            PasswordSetupToken token = PasswordSetupToken.generateFor(pendingUser.getId(), Duration.ofHours(4));
            String encodedPassword = "$2a$10$encodedPassword";

            when(tokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(token));
            when(userRepository.findById(token.getUserId())).thenReturn(Optional.of(pendingUser));
            when(passwordEncoder.encode(password)).thenReturn(encodedPassword);
            when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(tokenRepository.save(any(PasswordSetupToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

            PasswordSetupService.SetupPasswordCommand command =
                    new PasswordSetupService.SetupPasswordCommand(plainToken, password, password);

            // When
            User result = passwordSetupService.completePasswordSetup(command, ipAddress);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.getUsername()).isEqualTo(pendingUser.getUsername());

            verify(passwordValidator).validateBasic(password);
            verify(passwordEncoder).encode(password);
            verify(userRepository).save(any(User.class));
            verify(tokenRepository).save(any(PasswordSetupToken.class));
        }

        @Test
        @DisplayName("should reject invalid password complexity")
        void shouldRejectInvalidPasswordComplexity() {
            // Given
            String plainToken = "valid-token";
            String weakPassword = "weak";
            TokenHash tokenHash = TokenHash.hash(plainToken);
            User pendingUser = createPendingUser();
            PasswordSetupToken token = PasswordSetupToken.generateFor(pendingUser.getId(), Duration.ofHours(4));

            when(tokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(token));
            when(userRepository.findById(token.getUserId())).thenReturn(Optional.of(pendingUser));

            doThrow(new PasswordValidationException(PasswordValidationException.Violation.TOO_SHORT))
                    .when(passwordValidator).validateBasic(weakPassword);

            PasswordSetupService.SetupPasswordCommand command =
                    new PasswordSetupService.SetupPasswordCommand(plainToken, weakPassword, weakPassword);

            // When/Then
            assertThatThrownBy(() -> passwordSetupService.completePasswordSetup(command, "192.168.1.1"))
                    .isInstanceOf(PasswordValidationException.class)
                    .hasMessageContaining("Password must be at least 12 characters long");

            verify(passwordValidator).validateBasic(weakPassword);
            verify(passwordEncoder, never()).encode(anyString());
        }

        @Test
        @DisplayName("should reject password confirmation mismatch before touching the token")
        void shouldRejectPasswordConfirmationMismatch() {
            PasswordSetupService.SetupPasswordCommand command =
                    new PasswordSetupService.SetupPasswordCommand("any-token", "Password123!", "DifferentPassword123!");

            assertThatThrownBy(() -> passwordSetupService.completePasswordSetup(command, "192.168.1.1"))
                    .isInstanceOf(PasswordsDoNotMatchException.class)
                    .hasMessage("Passwords do not match");

            verifyNoInteractions(tokenRepository, userRepository, passwordValidator, passwordEncoder);
        }

        @Test
        @DisplayName("should reject expired token")
        void shouldRejectExpiredToken() {
            // Given
            String plainToken = "expired-token";
            TokenHash tokenHash = TokenHash.hash(plainToken);
            User pendingUser = createPendingUser();
            PasswordSetupToken token = PasswordSetupToken.generateFor(pendingUser.getId(), Duration.ofMillis(1));
            // Wait for token to expire
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }

            when(tokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(token));

            PasswordSetupService.SetupPasswordCommand command =
                    new PasswordSetupService.SetupPasswordCommand(plainToken, "SecurePassword123!", "SecurePassword123!");

            // When/Then
            assertThatThrownBy(() -> passwordSetupService.completePasswordSetup(command, "192.168.1.1"))
                    .isInstanceOf(TokenValidationException.class)
                    .hasMessage("Token has expired");

            verify(passwordValidator, never()).validateBasic(anyString());
        }

        @Test
        @DisplayName("should mark token as used after successful setup")
        void shouldMarkTokenAsUsedAfterSuccessfulSetup() {
            // Given
            String plainToken = "valid-token";
            String password = "SecurePassword123!";
            String ipAddress = "192.168.1.100";
            TokenHash tokenHash = TokenHash.hash(plainToken);
            User pendingUser = createPendingUser();
            PasswordSetupToken token = PasswordSetupToken.generateFor(pendingUser.getId(), Duration.ofHours(4));
            String encodedPassword = "$2a$10$encodedPassword";

            when(tokenRepository.findByTokenHash(tokenHash)).thenReturn(Optional.of(token));
            when(userRepository.findById(token.getUserId())).thenReturn(Optional.of(pendingUser));
            when(passwordEncoder.encode(password)).thenReturn(encodedPassword);
            when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(tokenRepository.save(any(PasswordSetupToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

            PasswordSetupService.SetupPasswordCommand command =
                    new PasswordSetupService.SetupPasswordCommand(plainToken, password, password);

            // When
            passwordSetupService.completePasswordSetup(command, ipAddress);

            // Then
            assertThat(token.isUsed()).isTrue();
            assertThat(token.getUsedByIp()).isEqualTo(ipAddress);
        }
    }

    @Nested
    @DisplayName("requestNewToken() tests")
    class RequestNewTokenTests {

        @Test
        @DisplayName("should generate and send new token for pending activation user when email matches activation contact")
        void shouldGenerateNewTokenForPendingActivationUser() {
            // Given
            String registrationNumber = "ZBM0101";
            String email = "test@example.com";
            User user = createPendingUser();

            when(userRepository.findByAnyUsername(registrationNumber)).thenReturn(Optional.of(user));
            when(activationContactVerifier.isActivationContact(user.getId(), email)).thenReturn(true);
            when(tokenRepository.save(any(PasswordSetupToken.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(templateRenderer.renderHtml(any(), any())).thenReturn("<html>email body</html>");
            when(templateRenderer.renderText(any(), any())).thenReturn("text body");

            // When
            passwordSetupService.requestNewToken(registrationNumber, email);

            // Then
            verify(tokenRepository).invalidateAllForUser(user.getId());
            verify(tokenRepository).save(any(PasswordSetupToken.class));
            ArgumentCaptor<EmailMessage> messageCaptor = ArgumentCaptor.forClass(EmailMessage.class);
            verify(emailService).send(messageCaptor.capture());
            assertThat(messageCaptor.getValue().to()).isEqualTo(email);
        }

        @Test
        @DisplayName("should send the link to the entered e-mail when the account is requested by its altUsername")
        void shouldAcceptAltUsernameOfPendingAccount() {
            String email = "test@example.com";
            User taken = User.createdUser("EXT0001").replaceUsername("ZBM0101");
            when(userRepository.findByAnyUsername("EXT0001")).thenReturn(Optional.of(taken));
            when(activationContactVerifier.isActivationContact(taken.getId(), email)).thenReturn(true);
            when(tokenRepository.save(any(PasswordSetupToken.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(templateRenderer.renderHtml(any(), any())).thenReturn("<html>email body</html>");
            when(templateRenderer.renderText(any(), any())).thenReturn("text body");

            passwordSetupService.requestNewToken("EXT0001", email);

            verify(tokenRepository).invalidateAllForUser(taken.getId());
            ArgumentCaptor<EmailMessage> messageCaptor = ArgumentCaptor.forClass(EmailMessage.class);
            verify(emailService).send(messageCaptor.capture());
            assertThat(messageCaptor.getValue().to()).isEqualTo(email);
        }

        @Test
        @DisplayName("should complete normally without sending an email or generating a token when email does not match activation contact")
        void shouldSendNothingWhenEmailDoesNotMatchActivationContact() {
            // Given
            String registrationNumber = "ZBM0101";
            String foreignEmail = "attacker@example.com";
            User user = createPendingUser();

            when(userRepository.findByAnyUsername(registrationNumber)).thenReturn(Optional.of(user));
            when(activationContactVerifier.isActivationContact(user.getId(), foreignEmail)).thenReturn(false);

            // When
            passwordSetupService.requestNewToken(registrationNumber, foreignEmail);

            // Then
            verify(tokenRepository, never()).invalidateAllForUser(any());
            verify(tokenRepository, never()).save(any(PasswordSetupToken.class));
            verify(emailService, never()).send(any(EmailMessage.class));
        }

        @Test
        @DisplayName("should throw TokenValidationException when user not found")
        void shouldThrowExceptionWhenUserNotFound() {
            // Given
            String registrationNumber = "ZBM0101";
            String email = "test@example.com";

            when(userRepository.findByAnyUsername(registrationNumber)).thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> passwordSetupService.requestNewToken(registrationNumber, email))
                    .isInstanceOf(TokenValidationException.class)
                    .hasMessage("User not found");
        }

        @Test
        @DisplayName("should throw TokenValidationException when account is not pending activation")
        void shouldThrowExceptionWhenAccountNotPendingActivation() {
            // Given
            String registrationNumber = "ZBM0101";
            String email = "test@example.com";
            User activeUser = UserTestDataBuilder.aMemberUser().build();

            when(userRepository.findByAnyUsername(registrationNumber)).thenReturn(Optional.of(activeUser));

            // When/Then
            assertThatThrownBy(() -> passwordSetupService.requestNewToken(registrationNumber, email))
                    .isInstanceOf(TokenValidationException.class)
                    .hasMessageContaining("not in pending activation status");
        }

        @Test
        @DisplayName("should match email case-insensitively and after trimming")
        void shouldMatchEmailTrimmedAndCaseInsensitive() {
            // Given
            String registrationNumber = "ZBM0101";
            String enteredEmail = "  Test@Example.com  ";
            User user = createPendingUser();

            when(userRepository.findByAnyUsername(registrationNumber)).thenReturn(Optional.of(user));
            when(activationContactVerifier.isActivationContact(user.getId(), enteredEmail)).thenReturn(true);
            when(tokenRepository.save(any(PasswordSetupToken.class))).thenAnswer(invocation -> invocation.getArgument(0));
            when(templateRenderer.renderHtml(any(), any())).thenReturn("<html>email body</html>");
            when(templateRenderer.renderText(any(), any())).thenReturn("text body");

            // When
            passwordSetupService.requestNewToken(registrationNumber, enteredEmail);

            // Then
            verify(emailService).send(any(EmailMessage.class));
        }

        @Test
        @DisplayName("should complete normally without sending an email when no ActivationContactVerifier is available (fail closed)")
        void shouldSendNothingWhenVerifierIsUnavailable() {
            // Given - a module bootstrapped without the members adapter (e.g. an isolated
            // module test) has no ActivationContactVerifier bean at all.
            String registrationNumber = "ZBM0101";
            String email = "test@example.com";
            User user = createPendingUser();

            when(userRepository.findByAnyUsername(registrationNumber)).thenReturn(Optional.of(user));

            PasswordSetupService serviceWithoutVerifier = createService(fixedProvider((ActivationContactVerifier) null));

            // When
            serviceWithoutVerifier.requestNewToken(registrationNumber, email);

            // Then
            verify(tokenRepository, never()).invalidateAllForUser(any());
            verify(tokenRepository, never()).save(any(PasswordSetupToken.class));
            verify(emailService, never()).send(any(EmailMessage.class));
        }
    }

    @Nested
    @DisplayName("cleanupExpiredTokens() tests")
    class CleanupExpiredTokensTests {

        @Test
        @DisplayName("should delete expired tokens as of the current real time and return their count")
        void shouldDeleteExpiredTokensAsOfNow() {
            when(tokenRepository.deleteExpiredTokens(any(Instant.class))).thenReturn(3);
            Instant before = Instant.now();

            int deleted = passwordSetupService.cleanupExpiredTokens();

            ArgumentCaptor<Instant> cutOff = ArgumentCaptor.forClass(Instant.class);
            verify(tokenRepository).deleteExpiredTokens(cutOff.capture());
            assertThat(deleted).isEqualTo(3);
            assertThat(cutOff.getValue()).isBetween(before, Instant.now());
        }

        @Test
        @DisplayName("should return zero when no token expired")
        void shouldReturnZeroWhenNothingExpired() {
            when(tokenRepository.deleteExpiredTokens(any(Instant.class))).thenReturn(0);

            assertThat(passwordSetupService.cleanupExpiredTokens()).isZero();
        }

        @Test
        @DisplayName("should pass a failure on, so that the job run is recorded as failed")
        void shouldPropagateFailure() {
            when(tokenRepository.deleteExpiredTokens(any(Instant.class))).thenThrow(new IllegalStateException("db down"));

            assertThatThrownBy(() -> passwordSetupService.cleanupExpiredTokens())
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("db down");
        }
    }

    // Helper methods

    private User createPendingUser() {
        return UserTestDataBuilder.aPendingUser().build();
    }
}

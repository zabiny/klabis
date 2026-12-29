package com.klabis.common.users.application;

import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.api.extension.ExtendWith;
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

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(OutputCaptureExtension.class)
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

        private static final String SETUP_URL = "https://localhost:8443/password-setup?token=test-token-123";

        @Test
        @DisplayName("should send the activation e-mail in Czech, naming the account by its login name")
        void shouldSendActivationEmailInCzech() {
            passwordSetupService.sendPasswordSetupEmail("ZBM2501", "eva@example.com", "test-token-123");

            EmailMessage message = sentMessage();
            assertThat(message.to()).isEqualTo("eva@example.com");
            assertThat(message.subject()).isEqualTo("Aktivace účtu v Klabisu");
            assertThat(message.htmlBody())
                    .containsPattern("<h1[^>]*>Aktivace účtu v Klabisu</h1>")
                    .contains("Dobrý den,")
                    .containsPattern("pro účet <strong[^>]*>ZBM2501</strong> v Klabisu byla vyžádána aktivace\\.")
                    .contains("Nastavte si heslo a účet bude hned připravený k přihlášení.")
                    .containsPattern("<a[^>]*href=\"" + java.util.regex.Pattern.quote(SETUP_URL) + "\"[^>]*>Nastavit heslo</a>")
                    .contains("Platnost odkazu: 4 h. Pokud jste o aktivaci nežádali, můžete tento e-mail ignorovat.")
                    .contains("Tuto zprávu poslal automaticky Klabis, neodpovídejte na ni.")
                    .doesNotContain("Nastavení notifikací")
                    .doesNotContain("Welcome");
            assertThat(message.textBody())
                    .contains("Aktivace účtu v Klabisu")
                    .contains("Dobrý den,")
                    .contains("pro účet ZBM2501 v Klabisu byla vyžádána aktivace. Nastavte si heslo a účet bude hned připravený k přihlášení.")
                    .contains("Nastavit heslo: " + SETUP_URL)
                    .contains("Platnost odkazu: 4 h. Pokud jste o aktivaci nežádali, můžete tento e-mail ignorovat.")
                    .contains("Tuto zprávu poslal automaticky Klabis, neodpovídejte na ni.")
                    .doesNotContain("Nastavení notifikací");
        }

        @Test
        @DisplayName("should name the current login name of the account when the link is requested")
        void shouldNameAccountOfRequestedLink() {
            User taken = User.createdUser("EXT0001").replaceUsername("ZBM0101");
            when(userRepository.findByAnyUsername("EXT0001")).thenReturn(Optional.of(taken));
            when(activationContactVerifier.isActivationContact(taken.getId(), "eva@example.com")).thenReturn(true);
            when(tokenRepository.save(any(PasswordSetupToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

            passwordSetupService.requestNewToken("EXT0001", "eva@example.com");

            assertThat(sentMessage().textBody())
                    .contains("pro účet ZBM0101 v Klabisu")
                    .doesNotContain("User");
        }

        @ParameterizedTest
        @ValueSource(strings = {"password-setup.html", "layout.html"})
        @DisplayName("should send the plain text only when the HTML cannot be rendered")
        void shouldSendPlainTextWhenHtmlFails(String failingTemplate, CapturedOutput output) {
            failingTemplates.add(failingTemplate);

            passwordSetupService.sendPasswordSetupEmail("ZBM2501", "eva@example.com", "test-token-123");

            EmailMessage message = sentMessage();
            assertThat(message.hasHtmlBody()).isFalse();
            assertThat(message.textBody()).contains("ZBM2501", "Nastavit heslo: " + SETUP_URL);
            assertThat(output).contains("ERROR", "email/password-setup.html")
                    .doesNotContain("eva@example.com");
        }

        @Test
        @DisplayName("should only log the failure when the plain text cannot be rendered")
        void shouldLogWhenPlainTextFails(CapturedOutput output) {
            failingTemplates.add("password-setup.txt");

            assertThatCode(() -> passwordSetupService
                    .sendPasswordSetupEmail("ZBM2501", "eva@example.com", "test-token-123"))
                    .doesNotThrowAnyException();

            verify(emailService, never()).send(any(EmailMessage.class));
            assertThat(output).contains("ERROR", "Activation e-mail")
                    .doesNotContain("eva@example.com");
        }

        private EmailMessage sentMessage() {
            ArgumentCaptor<EmailMessage> messageCaptor = ArgumentCaptor.forClass(EmailMessage.class);
            verify(emailService).send(messageCaptor.capture());
            return messageCaptor.getValue();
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
        @DisplayName("should complete normally without sending an email or touching tokens when user not found")
        void shouldSendNothingWhenUserNotFound() {
            String registrationNumber = "ZBM0101";
            when(userRepository.findByAnyUsername(registrationNumber)).thenReturn(Optional.empty());

            passwordSetupService.requestNewToken(registrationNumber, "test@example.com");

            verifyNoInteractions(tokenRepository, emailService);
        }

        @Test
        @DisplayName("should complete normally without sending an email or touching tokens when account is not pending activation")
        void shouldSendNothingWhenAccountNotPendingActivation() {
            String registrationNumber = "ZBM0101";
            User activeUser = UserTestDataBuilder.aMemberUser().build();
            when(userRepository.findByAnyUsername(registrationNumber)).thenReturn(Optional.of(activeUser));

            passwordSetupService.requestNewToken(registrationNumber, "test@example.com");

            verifyNoInteractions(tokenRepository, emailService);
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

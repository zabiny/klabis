package com.klabis.common.users.application;

import com.klabis.common.PIDataMaskingUtil;
import com.klabis.common.email.EmailComposer;
import com.klabis.common.email.EmailComposerDraftBuilder;
import com.klabis.common.email.EmailService;
import com.klabis.common.templating.Template;
import com.klabis.common.templating.TemplateRenderer;
import com.klabis.common.users.domain.*;
import com.klabis.common.users.domain.PasswordSetupTokenRepository;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.Assert;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

@Service
class PasswordSetupServiceImpl implements PasswordSetupService {

    private static final Logger log = LoggerFactory.getLogger(PasswordSetupServiceImpl.class);

    private static final String ACTIVATION_SUBJECT = "Aktivace účtu v Klabisu";
    private static final String ACTIVATION_HTML_TEMPLATE = "templates/email/password-setup.html";
    private static final String ACTIVATION_TEXT_TEMPLATE = "templates/email/password-setup.txt";

    private final PasswordSetupTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    private final TemplateRenderer templateRenderer;
    private final EmailComposer emailComposer;
    private final PasswordEncoder passwordEncoder;
    private final PasswordComplexityValidator passwordValidator;
    private final ObjectProvider<ActivationContactVerifier> activationContactVerifier;
    private final PasswordSetupProperties passwordSetupProperties;

    PasswordSetupServiceImpl(
            PasswordSetupTokenRepository tokenRepository,
            UserRepository userRepository,
            EmailService emailService,
            TemplateRenderer templateRenderer,
            EmailComposer emailComposer,
            PasswordEncoder passwordEncoder,
            PasswordComplexityValidator passwordValidator,
            ObjectProvider<ActivationContactVerifier> activationContactVerifier,
            PasswordSetupProperties passwordSetupProperties) {
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.emailService = emailService;
        this.templateRenderer = templateRenderer;
        this.emailComposer = emailComposer;
        this.passwordEncoder = passwordEncoder;
        this.passwordValidator = passwordValidator;
        this.activationContactVerifier = activationContactVerifier;
        this.passwordSetupProperties = passwordSetupProperties;
    }

    @Override
    @Transactional
    public GeneratedTokenResult generateToken(User user) {
        Assert.notNull(user, "User is required");
        Assert.state(user.getAccountStatus() == AccountStatus.PENDING_ACTIVATION,
                "User must be in PENDING_ACTIVATION status");

        tokenRepository.invalidateAllForUser(user.getId());

        Duration validity = Duration.ofHours(passwordSetupProperties.getToken().getExpirationHours());
        PasswordSetupToken token = PasswordSetupToken.generateFor(user.getId(), validity);
        tokenRepository.save(token);

        return new GeneratedTokenResult(token, token.getPlainText());
    }

    @Override
    public void sendPasswordSetupEmail(String username, String email, String plainToken) {
        Assert.hasText(username, "Username is required");
        Assert.hasText(email, "Email is required");
        Assert.hasText(plainToken, "Token is required");

        try {
            Map<String, Object> accountVariables = Map.of("username", username);

            emailService.send(emailComposer.compose(EmailComposerDraftBuilder.builder()
                    .to(email)
                    .subject(ACTIVATION_SUBJECT)
                    .heading(ACTIVATION_SUBJECT)
                    .contentTemplate(ACTIVATION_HTML_TEMPLATE)
                    .htmlContent(() -> renderActivationContent(ACTIVATION_HTML_TEMPLATE, accountVariables))
                    .textContent(renderActivationContent(ACTIVATION_TEXT_TEMPLATE, accountVariables))
                    .action(new EmailComposer.Link("Nastavit heslo", buildSetupUrl(plainToken)))
                    .noteBelowAction("Platnost odkazu: %d h. Pokud jste o aktivaci nežádali, můžete tento e-mail ignorovat."
                            .formatted(passwordSetupProperties.getToken().getExpirationHours()))
                    .build()));
            log.info("Password setup email to {} handed over for sending", PIDataMaskingUtil.maskEmail(email));
        } catch (RuntimeException e) {
            // A failed e-mail does not undo the action; the message is left out as it may hold personal data
            log.error("Activation e-mail cannot be prepared or sent ({})", e.getClass().getName());
        }
    }

    private String renderActivationContent(String path, Map<String, Object> variables) {
        return templateRenderer.render(new Template(new ClassPathResource(path), variables));
    }

    @Override
    @Transactional(readOnly = true)
    public PasswordSetupToken validateToken(String plainToken) {
        PasswordSetupToken token = findValidToken(plainToken);

        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new TokenValidationException("User not found"));

        if (user.getAccountStatus() != AccountStatus.PENDING_ACTIVATION) {
            throw new TokenValidationException("Account is not in pending activation status");
        }

        log.info("Validated password setup token for user {}", user.getId());

        return token;
    }

    @Override
    @Transactional
    public User completePasswordSetup(SetupPasswordCommand command, String ipAddress) {
        if (!command.password().equals(command.passwordConfirmation())) {
            throw new PasswordsDoNotMatchException();
        }

        PasswordSetupToken token = findValidToken(command.token());

        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new TokenValidationException("User not found"));

        passwordValidator.validateBasic(command.password());

        String newPasswordHash = passwordEncoder.encode(command.password());

        User activatedUser = user.activateWithPassword(newPasswordHash);
        User savedUser = userRepository.save(activatedUser);

        token.markAsUsed(ipAddress);
        tokenRepository.save(token);

        log.info("Completed password setup for user {}", user.getId());

        return savedUser;
    }

    @Override
    @Transactional
    @RateLimiter(name = "#p0")
    public void requestNewToken(String registrationNumber, String email) {
        Assert.hasText(email, "Email is required");

        User user = userRepository.findByAnyUsername(registrationNumber).orElse(null);
        if (user == null) {
            log.warn("Activation e-mail request rejected: User not found");
            return;
        }

        if (user.getAccountStatus() != AccountStatus.PENDING_ACTIVATION) {
            log.warn("Activation e-mail request rejected: Account is not in pending activation status");
            return;
        }

        ActivationContactVerifier verifier = activationContactVerifier.getIfAvailable();
        // Fail closed: a module bootstrapped without the members adapter (e.g. isolated
        // module tests) has no verifier bean. Treat that exactly like "no match" rather
        // than sending a link nobody could actually confirm ownership of.
        boolean isActivationContact = verifier != null && verifier.isActivationContact(user.getId(), email);

        if (!isActivationContact) {
            // Neutral outcome by design (D1): never reveal whether the address matched,
            // so the form cannot be used to enumerate members' e-mail addresses.
            log.warn("Activation e-mail not sent for user {} ({}): the entered e-mail is not an activation contact of this account (e-mail mismatch, or the account holder cannot self-activate, e.g. a minor)", user.getId(), registrationNumber);
            return;
        }

        GeneratedTokenResult result = generateToken(user);

        sendPasswordSetupEmail(user.getUsername(), email, result.plainToken());

        log.info("Password setup token reissued for user {}", user.getId());
    }

    @Override
    public int cleanupExpiredTokens() {
        log.info("Starting password setup token cleanup job");

        int deletedCount = tokenRepository.deleteExpiredTokens(Instant.now());

        if (deletedCount > 0) {
            log.info("Token cleanup completed: {} expired tokens deleted", deletedCount);
        } else {
            log.info("Token cleanup completed: no expired tokens found");
        }

        return deletedCount;
    }

    private String buildSetupUrl(String plainToken) {
        return UriComponentsBuilder.fromUriString(passwordSetupProperties.getBaseUrl())
                .path("/password-setup")
                .queryParam("token", plainToken)
                .build()
                .toUriString();
    }

    private PasswordSetupToken findValidToken(String plainToken) {
        TokenHash tokenHash = TokenHash.hash(plainToken);

        PasswordSetupToken token = tokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new TokenValidationException("Invalid token"));

        if (token.isExpired()) {
            throw new TokenExpiredException("Token has expired");
        }

        if (token.isUsed()) {
            throw new TokenAlreadyUsedException("Token has already been used");
        }

        return token;
    }
}

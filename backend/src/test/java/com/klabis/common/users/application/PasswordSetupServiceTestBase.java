package com.klabis.common.users.application;

import com.klabis.common.email.EmailComposer;
import com.klabis.common.email.EmailProperties;
import com.klabis.common.email.EmailService;
import com.klabis.common.templating.TemplateRenderer;
import com.klabis.common.templating.ThymeleafTemplateRenderer;
import com.klabis.common.users.domain.UserRepository;
import com.klabis.common.users.domain.PasswordSetupTokenRepository;
import com.klabis.common.users.passwordsetup.TestConfigurationHelper;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashSet;
import java.util.Set;

@ExtendWith(MockitoExtension.class)
public abstract class PasswordSetupServiceTestBase {

    @Mock
    protected PasswordSetupTokenRepository tokenRepository;

    @Mock
    protected UserRepository userRepository;

    @Mock
    protected EmailService emailService;

    @Mock
    protected PasswordEncoder passwordEncoder;

    @Spy
    protected PasswordComplexityValidator passwordValidator = new PasswordComplexityValidator();

    @Mock
    protected ActivationContactVerifier activationContactVerifier;

    protected PasswordSetupService createService() {
        return createService(fixedProvider(activationContactVerifier));
    }

    protected PasswordSetupService createService(ObjectProvider<ActivationContactVerifier> activationContactVerifierProvider) {
        return new PasswordSetupServiceImpl(
                tokenRepository,
                userRepository,
                emailService,
                templateRenderer,
                createEmailComposer(),
                passwordEncoder,
                passwordValidator,
                activationContactVerifierProvider,
                TestConfigurationHelper.createDefaultPasswordSetupProperties()
        );
    }

    /** File names of templates which the renderer of the service under test fails to render. */
    protected final Set<String> failingTemplates = new HashSet<>();

    private final ThymeleafTemplateRenderer thymeleaf = new ThymeleafTemplateRenderer();

    private final TemplateRenderer templateRenderer = template -> {
        if (failingTemplates.contains(template.getTemplateName())) {
            throw new IllegalStateException("Cannot render for eva@example.com");
        }
        return thymeleaf.render(template);
    };

    private EmailComposer createEmailComposer() {
        return new EmailComposer(templateRenderer, TestConfigurationHelper.createDefaultClubProperties(),
                EmailProperties.withFrom("noreply@klabis.cz"));
    }

    /**
     * A minimal {@link ObjectProvider} always resolving to the given value (or absent, for
     * {@code null}) - {@code ObjectProvider} cannot be a lambda target since it also extends
     * {@code Iterable}.
     */
    protected static <T> ObjectProvider<T> fixedProvider(T value) {
        return new ObjectProvider<>() {
            @Override
            public T getObject() {
                return value;
            }

            @Override
            public java.util.Iterator<T> iterator() {
                return (value == null ? java.util.List.<T>of() : java.util.List.of(value)).iterator();
            }
        };
    }
}

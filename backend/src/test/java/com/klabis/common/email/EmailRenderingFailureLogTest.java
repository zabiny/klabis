package com.klabis.common.email;

import com.klabis.common.ClubProperties;
import com.klabis.common.templating.Template;
import com.klabis.common.templating.ThymeleafTemplateRenderer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boots Spring only for the logging configuration of the application: Thymeleaf has a logger of its own.
 */
@DisplayName("log of a template rendering failure")
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(classes = EmailRenderingFailureLogTest.Config.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class EmailRenderingFailureLogTest {

    // Not @TestConfiguration, which would make Spring Boot boot the whole application
    @Configuration(proxyBeanMethods = false)
    static class Config {
    }

    public static class Person {
        public String getName() {
            throw new IllegalStateException("Cannot format Jan Novák eva@example.com");
        }
    }

    @Test
    @DisplayName("is one error line without personal data")
    void oneErrorLineWithoutPersonalData(CapturedOutput output) {
        ThymeleafTemplateRenderer renderer = new ThymeleafTemplateRenderer();
        EmailComposer composer = new EmailComposer(renderer, new ClubProperties(),
                EmailProperties.withFrom("noreply@klabis.cz"));
        Template broken = new Template(htmlTemplate("<p th:text=\"${person.name}\">x</p>"),
                Map.of("person", new Person()));

        EmailMessage message = composer.compose(EmailComposerDraftBuilder.builder()
                .to("eva@example.com")
                .subject("Předmět")
                .heading("Nadpis")
                .contentTemplate("email/broken.html")
                .htmlContent(() -> renderer.render(broken))
                .textContent("Text")
                .build());

        assertThat(message.hasHtmlBody()).isFalse();
        assertThat(output).contains("email/broken.html")
                .containsOnlyOnce("ERROR")
                .doesNotContain("Novák")
                .doesNotContain("eva@example.com");
    }

    // The renderer picks the HTML mode by the file name
    private static Resource htmlTemplate(String content) {
        return new ByteArrayResource(content.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return "broken.html";
            }
        };
    }
}

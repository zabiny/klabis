package com.klabis.notifications.application;

import com.klabis.common.templating.ThymeleafTemplateRenderer;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.TestNotificationConfiguration;
import com.klabis.notifications.TestNotificationPropertiesConfiguration;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationType;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.infrastructure.rendering.NotificationMessageFactory;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.thymeleaf.autoconfigure.ThymeleafAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.thymeleaf.TemplateEngine;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@DisplayName("NotificationRendering with the template adapter")
@SpringBootTest(classes = {ThymeleafAutoConfiguration.class, NotificationRenderingTest.Config.class})
class NotificationRenderingTest {

    private static final UserId MINOR = new UserId(UUID.randomUUID());
    private static final UserId GUARDIAN = new UserId(UUID.randomUUID());

    @TestConfiguration
    @Import({TestNotificationConfiguration.class, TestNotificationPropertiesConfiguration.class,
            NotificationTypes.class, NotificationTypeRegistry.class, NotificationRendering.class,
            NotificationMessageFactory.class, NotificationRenderer.class})
    static class Config {
        @Bean
        ThymeleafTemplateRenderer templateRenderer(TemplateEngine templateEngine) {
            return new ThymeleafTemplateRenderer(templateEngine);
        }
    }

    @MockitoBean
    private Members members;

    @Autowired
    private NotificationRendering rendering;

    private TestNotification guardianCopy() {
        when(members.findByIds(anyCollection())).thenReturn(Map.of(
                MemberId.fromUserId(MINOR), MemberDtoBuilder.builder().memberId(MINOR.uuid())
                        .firstName("Jan").lastName("Novák").build(),
                MemberId.fromUserId(GUARDIAN), MemberDtoBuilder.builder().memberId(GUARDIAN.uuid())
                        .firstName("Eva").lastName("Nováková").build()));
        return new TestNotification(GUARDIAN, Instant.parse("2026-03-01T10:00:00Z"), MINOR, "zůstatek");
    }

    @Test
    @DisplayName("renders the feed title and text with the addressee name, the mapper variables and a relative link")
    void rendersFeed() {
        RenderedNotification rendered = rendering.render(guardianCopy(), NotificationChannel.FEED);

        assertThat(rendered.title()).isEqualTo("Titulek feed: Jan Novák");
        assertThat(rendered.text()).isEqualTo("Text feed: zůstatek pro Jan Novák odkaz /test-targets/" + MINOR.uuid());
        assertThat(rendered.targetPath()).isEqualTo("/test-targets/" + MINOR.uuid());
    }

    @Test
    @DisplayName("renders the push templates with a relative target path")
    void rendersPush() {
        RenderedNotification rendered = rendering.render(guardianCopy(), NotificationChannel.PUSH);

        assertThat(rendered.title()).isEqualTo("Titulek push: Jan Novák");
        assertThat(rendered.text()).isEqualTo("Text push: zůstatek");
        assertThat(rendered.targetPath()).isEqualTo("/test-targets/" + MINOR.uuid());
    }

    @Test
    @DisplayName("renders the e-mail subject and the HTML body with the link prefixed by the configured base URL")
    void rendersEmail() {
        RenderedNotification rendered = rendering.render(guardianCopy(), NotificationChannel.EMAIL);

        assertThat(rendered.title()).isEqualTo("Titulek email: Jan Novák");
        assertThat(rendered.text()).contains("<span>zůstatek</span>")
                .contains("href=\"https://klabis.example.org/test-targets/" + MINOR.uuid() + "\"");
        assertThat(rendered.targetPath()).isEqualTo("/test-targets/" + MINOR.uuid());
    }

    @Test
    @DisplayName("template variables hold the common attributes with recipient and addressee names")
    void variablesHoldCommonAttributes() {
        TestNotification notification = guardianCopy();

        Map<String, Object> variables = rendering.variablesOf(notification);

        assertThat(variables)
                .containsEntry("notificationId", notification.getId().value())
                .containsEntry("type", "test-notification")
                .containsEntry("createdAt", notification.getOccurredAt())
                .containsEntry("forGuardian", true)
                .containsEntry("label", "zůstatek");
        assertThat(variables.get("recipient")).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .containsEntry("name", "Eva Nováková").containsEntry("id", GUARDIAN.uuid());
        assertThat(variables.get("addressee")).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.MAP)
                .containsEntry("name", "Jan Novák");
    }

    @Test
    @DisplayName("reports the templates missing for a type")
    void reportsMissingTemplates() {
        assertThat(NotificationRenderer.missingTemplates(TestNotification.TYPE)).isEmpty();
        assertThat(NotificationRenderer.missingTemplates(new NotificationType("no-such-type"))).hasSize(6)
                .contains("templates/notifications/no-such-type/email-text.html",
                        "templates/notifications/no-such-type/feed-title.txt");
    }
}

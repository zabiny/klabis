package com.klabis.notifications.application;

import com.klabis.common.templating.ThymeleafTemplateRenderer;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.members.LegalGuardians;
import com.klabis.notifications.TestNotificationPropertiesConfiguration;
import com.klabis.notifications.domain.CapacityReachedHandler;
import com.klabis.notifications.domain.CapacityReachedNotification;
import com.klabis.notifications.domain.CapacityReachedNotification.Limit;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.infrastructure.rendering.CapacityReachedLinkBuilder;
import com.klabis.notifications.infrastructure.rendering.NotificationMessageFactory;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@DisplayName("capacity-reached templates")
@SpringBootTest(classes = {ThymeleafAutoConfiguration.class, CapacityReachedTemplatesTest.Config.class})
class CapacityReachedTemplatesTest {

    private static final MemberId COORDINATOR = new MemberId(UUID.randomUUID());
    private static final UUID EVENT = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    @TestConfiguration
    @Import({CapacityReachedMapper.class, NotificationTypes.class, NotificationTypeRegistry.class,
            TestNotificationPropertiesConfiguration.class, NotificationRendering.class,
            CapacityReachedLinkBuilder.class, NotificationMessageFactory.class, NotificationRenderer.class})
    static class Config {
        @Bean
        ThymeleafTemplateRenderer templateRenderer(TemplateEngine templateEngine) {
            return new ThymeleafTemplateRenderer(templateEngine);
        }

        @Bean
        CapacityReachedHandler capacityReachedHandler() {
            return new CapacityReachedHandler();
        }
    }

    @MockitoBean
    private Members members;
    @MockitoBean
    private LegalGuardians legalGuardians;

    @Autowired
    private NotificationRendering renderer;
    @Autowired
    private CapacityReachedHandler handler;

    @BeforeEach
    void knownCoordinator() {
        MemberDto coordinator = MemberDtoBuilder.builder().memberId(COORDINATOR.uuid()).firstName("Jan")
                .lastName("Novák").build();
        when(members.findById(COORDINATOR)).thenReturn(Optional.of(coordinator));
        when(members.findByIds(anyCollection())).thenReturn(Map.of(COORDINATOR, coordinator));
    }

    private CapacityReachedNotification notification(Limit limit) {
        return handler.onCapacityReached(Set.of(COORDINATOR), EVENT, "Oblastní žebříček", limit, NOW).getFirst();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(NotificationChannel.class)
    @DisplayName("accommodation limit names the event")
    void accommodationTexts(NotificationChannel channel) {
        RenderedNotification rendered = renderer.render(notification(Limit.ACCOMMODATION), channel);

        assertThat(rendered.title()).containsIgnoringCase("limit ubytování");
        assertThat(rendered.text()).contains("Oblastní žebříček").contains("limit ubytování");
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(NotificationChannel.class)
    @DisplayName("transport limit names the event")
    void transportTexts(NotificationChannel channel) {
        RenderedNotification rendered = renderer.render(notification(Limit.TRANSPORT), channel);

        assertThat(rendered.title()).containsIgnoringCase("limit dopravy");
        assertThat(rendered.text()).contains("Oblastní žebříček").contains("limit dopravy");
    }

    @Test
    @DisplayName("a guardian's copy names the coordinator")
    void guardianCopy() {
        var copy = notification(Limit.ACCOMMODATION).copyFor(new com.klabis.common.users.UserId(UUID.randomUUID()));

        for (NotificationChannel channel : NotificationChannel.values()) {
            assertThat(renderer.render(copy, channel).text()).contains("Jan Novák");
        }
    }

    @Test
    @DisplayName("e-mail links to the event")
    void emailLink() {
        RenderedNotification rendered = renderer.render(notification(Limit.TRANSPORT), NotificationChannel.EMAIL);

        assertThat(rendered.text()).contains("href=\"https://klabis.example.org/events/" + EVENT + "\"");
    }

    @Test
    @DisplayName("all six templates exist")
    void templatesExist() {
        assertThat(NotificationRenderer.missingTemplates(handler.type())).isEmpty();
    }
}

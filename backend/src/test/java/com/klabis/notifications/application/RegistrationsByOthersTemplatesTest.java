package com.klabis.notifications.application;

import com.klabis.common.templating.ThymeleafTemplateRenderer;
import com.klabis.common.users.UserId;
import com.klabis.members.LegalGuardianDto;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.TestNotificationPropertiesConfiguration;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.RegistrationByOthersNotification;
import com.klabis.notifications.domain.RegistrationsByOthersHandler;
import com.klabis.notifications.infrastructure.rendering.NotificationMessageFactory;
import com.klabis.notifications.infrastructure.rendering.RegistrationsByOthersLinkBuilder;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.application.RenderedNotification;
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
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@DisplayName("registrations-by-others templates")
@SpringBootTest(classes = {ThymeleafAutoConfiguration.class, RegistrationsByOthersTemplatesTest.Config.class})
class RegistrationsByOthersTemplatesTest {

    private static final MemberId MEMBER = new MemberId(UUID.randomUUID());
    private static final MemberId TRAINER = new MemberId(UUID.randomUUID());
    private static final UserId NON_MEMBER_GUARDIAN = UserId.newId();
    private static final UUID EVENT = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    @TestConfiguration
    @Import({RegistrationsByOthersMapper.class, NotificationTypes.class, NotificationTypeRegistry.class,
            TestNotificationPropertiesConfiguration.class, NotificationRendering.class,
            RegistrationsByOthersLinkBuilder.class, NotificationMessageFactory.class,
            NotificationRenderer.class})
    static class Config {
        @Bean
        ThymeleafTemplateRenderer templateRenderer(TemplateEngine templateEngine) {
            return new ThymeleafTemplateRenderer(templateEngine);
        }

        @Bean
        RegistrationsByOthersHandler registrationsByOthersHandler() {
            return new RegistrationsByOthersHandler();
        }
    }

    @MockitoBean
    private Members members;
    @MockitoBean
    private LegalGuardians legalGuardians;

    @Autowired
    private NotificationRendering renderer;
    @Autowired
    private RegistrationsByOthersHandler handler;

    @BeforeEach
    void knownPeople() {
        MemberDto member = MemberDtoBuilder.builder().memberId(MEMBER.uuid()).firstName("Jan").lastName("Novák")
                .build();
        MemberDto trainer = MemberDtoBuilder.builder().memberId(TRAINER.uuid()).firstName("Petr").lastName("Trenér")
                .build();
        when(members.findById(MEMBER)).thenReturn(Optional.of(member));
        when(members.findById(TRAINER)).thenReturn(Optional.of(trainer));
        when(members.findByIds(anyCollection())).thenReturn(Map.of(MEMBER, member, TRAINER, trainer));
        when(legalGuardians.findById(NON_MEMBER_GUARDIAN)).thenReturn(Optional.of(
                new LegalGuardianDto(NON_MEMBER_GUARDIAN.uuid(), "Eva", "Dlouhá", "eva@example.org",
                        LocalDateTime.now())));
    }

    private RegistrationByOthersNotification registered() {
        return handler.onRegistered(MEMBER, TRAINER.toUserId(), Set.of(), EVENT, "Oblastní žebříček", NOW)
                .orElseThrow();
    }

    private RegistrationByOthersNotification unregistered(UserId actor) {
        return handler.onUnregistered(MEMBER, actor, Set.of(), EVENT, "Oblastní žebříček", "Akce je plná", NOW)
                .orElseThrow();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(NotificationChannel.class)
    @DisplayName("registration names the event")
    void registrationTexts(NotificationChannel channel) {
        RenderedNotification rendered = renderer.render(registered(), channel);

        assertThat(rendered.title()).contains("Oblastní žebříček");
        assertThat(rendered.text()).contains("Oblastní žebříček").contains("přihlášen");
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = NotificationChannel.class, names = {"FEED", "EMAIL"})
    @DisplayName("feed and e-mail name who acted and the reason")
    void actorAndReason(NotificationChannel channel) {
        RenderedNotification rendered = renderer.render(unregistered(TRAINER.toUserId()), channel);

        assertThat(rendered.text()).contains("Petr Trenér").contains("Akce je plná").contains("odhlášen");
    }

    @Test
    @DisplayName("push never carries the reason")
    void pushWithoutReason() {
        RenderedNotification rendered = renderer.render(unregistered(TRAINER.toUserId()), NotificationChannel.PUSH);

        assertThat(rendered.text()).doesNotContain("Akce je plná").contains("Oblastní žebříček");
    }

    @Test
    @DisplayName("a non-member legal guardian is named from the guardian records")
    void nonMemberActorName() {
        RenderedNotification rendered = renderer.render(unregistered(NON_MEMBER_GUARDIAN), NotificationChannel.FEED);

        assertThat(rendered.text()).contains("Eva Dlouhá");
    }

    @Test
    @DisplayName("e-mail links to the event")
    void emailLink() {
        RenderedNotification rendered = renderer.render(registered(), NotificationChannel.EMAIL);

        assertThat(rendered.text()).contains("href=\"https://klabis.example.org/events/" + EVENT + "\"");
    }

    @Test
    @DisplayName("all six templates exist")
    void templatesExist() {
        assertThat(NotificationRenderer.missingTemplates(handler.type())).isEmpty();
    }
}

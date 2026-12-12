package com.klabis.notifications.application;

import com.klabis.common.templating.ThymeleafTemplateRenderer;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.TestNotificationPropertiesConfiguration;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.TrainingGroupPlacementHandler;
import com.klabis.notifications.domain.TrainingGroupPlacementNotification;
import com.klabis.notifications.infrastructure.rendering.NotificationMessageFactory;
import com.klabis.notifications.infrastructure.rendering.TrainingGroupPlacementLinkBuilder;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.application.RenderedNotification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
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
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@DisplayName("training-group-placement templates")
@SpringBootTest(classes = {ThymeleafAutoConfiguration.class, TrainingGroupPlacementTemplatesTest.Config.class})
class TrainingGroupPlacementTemplatesTest {

    private static final MemberId CHILD = new MemberId(UUID.randomUUID());
    private static final MemberId TRAINER = new MemberId(UUID.randomUUID());
    private static final UUID ZACI = UUID.randomUUID();
    private static final UUID DOROST = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    @TestConfiguration
    @Import({TrainingGroupPlacementMapper.class, NotificationTypes.class, NotificationTypeRegistry.class,
            TestNotificationPropertiesConfiguration.class, NotificationRendering.class,
            TrainingGroupPlacementLinkBuilder.class, NotificationMessageFactory.class,
            NotificationRenderer.class})
    static class Config {
        @Bean
        ThymeleafTemplateRenderer templateRenderer(TemplateEngine templateEngine) {
            return new ThymeleafTemplateRenderer(templateEngine);
        }

        @Bean
        TrainingGroupPlacementHandler trainingGroupPlacementHandler() {
            return new TrainingGroupPlacementHandler();
        }
    }

    @MockitoBean
    private Members members;

    @Autowired
    private NotificationRendering renderer;

    @Autowired
    private TrainingGroupPlacementHandler handler;

    @BeforeEach
    void knownMembers() {
        MemberDto child = MemberDtoBuilder.builder().memberId(CHILD.uuid()).firstName("Jan").lastName("Novák").build();
        MemberDto trainer = MemberDtoBuilder.builder().memberId(TRAINER.uuid()).firstName("Petr")
                .lastName("Trenér").build();
        when(members.findById(CHILD)).thenReturn(java.util.Optional.of(child));
        when(members.findByIds(anyCollection())).thenReturn(Map.of(CHILD, child, TRAINER, trainer));
    }

    private TrainingGroupPlacementNotification placement() {
        return handler.onPlaced(CHILD, ZACI, "Žáci", Set.of(TRAINER), null, false, NOW).getFirst();
    }

    private TrainingGroupPlacementNotification move() {
        return handler.onMoved(CHILD, null, ZACI, "Žáci", Set.of(TRAINER), DOROST, "Dorost", Set.of(), NOW)
                .stream().filter(n -> n.getRecipient().equals(TRAINER.toUserId())).findFirst().orElseThrow();
    }

    private static final String PLACEMENT_TEXT = "Jan Novák je nově v tréninkové skupině Žáci.";
    private static final String MOVE_TEXT = "Jan Novák přechází z tréninkové skupiny Dorost do skupiny Žáci.";

    static Stream<Arguments> feedAndPushTexts() {
        return Stream.of(
                Arguments.of(NotificationChannel.FEED, false, PLACEMENT_TEXT),
                Arguments.of(NotificationChannel.FEED, true, MOVE_TEXT),
                Arguments.of(NotificationChannel.PUSH, false, PLACEMENT_TEXT),
                Arguments.of(NotificationChannel.PUSH, true, MOVE_TEXT));
    }

    @ParameterizedTest(name = "{0} of a {1}")
    @MethodSource("feedAndPushTexts")
    @DisplayName("feed and push of a placement or a move name the member and the groups")
    void feedAndPushNameMemberAndGroups(NotificationChannel channel, boolean isMove, String expectedText) {
        TrainingGroupPlacementNotification notification = isMove ? move() : placement();

        RenderedNotification rendered = renderer.render(notification, channel);

        assertThat(rendered.title()).isEqualTo("Zařazení do tréninkové skupiny: Jan Novák");
        assertThat(rendered.text()).isEqualTo(expectedText);
    }

    @Test
    @DisplayName("guardian copy of the member's notification names the child")
    void feedForGuardian() {
        TrainingGroupPlacementNotification forMember = handler.onMoved(CHILD, null, ZACI, "Žáci", Set.of(), DOROST,
                "Dorost", Set.of(), NOW).getFirst();
        UserId guardian = new UserId(UUID.randomUUID());

        RenderedNotification rendered = renderer.render(forMember.copyFor(guardian), NotificationChannel.FEED);

        assertThat(rendered.text()).startsWith("Jan Novák přechází");
    }

    @Test
    @DisplayName("an unknown member is named neutrally")
    void unknownMember() {
        when(members.findById(CHILD)).thenReturn(java.util.Optional.empty());

        RenderedNotification rendered = renderer.render(placement(), NotificationChannel.FEED);

        assertThat(rendered.title()).isEqualTo("Zařazení do tréninkové skupiny: Člen");
    }

    @Test
    @DisplayName("e-mail of a move names both groups and links to the group the recipient can open")
    void email() {
        RenderedNotification rendered = renderer.render(move(), NotificationChannel.EMAIL);

        assertThat(rendered.title()).isEqualTo("Zařazení do tréninkové skupiny: Jan Novák");
        assertThat(rendered.text()).contains("Jan Novák").contains("Dorost").contains("Žáci")
                .contains("href=\"https://klabis.example.org/training-groups/" + ZACI + "\"");
    }

    @Test
    @DisplayName("e-mail of a placement names the group")
    void emailPlacement() {
        RenderedNotification rendered = renderer.render(placement(), NotificationChannel.EMAIL);

        assertThat(rendered.text()).contains("je nově v tréninkové skupině").contains("Žáci");
    }

    @Test
    @DisplayName("all six templates exist")
    void templatesExist() {
        assertThat(NotificationRenderer.missingTemplates(handler.type())).isEmpty();
    }
}

package com.klabis.notifications.application;

import com.klabis.common.templating.ThymeleafTemplateRenderer;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.GroupInvitationNotification;
import com.klabis.notifications.domain.GroupInvitationsHandler;
import com.klabis.notifications.TestNotificationPropertiesConfiguration;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.infrastructure.rendering.GroupInvitationsLinkBuilder;
import com.klabis.notifications.infrastructure.rendering.NotificationMessageFactory;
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
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@DisplayName("group-invitations templates")
@SpringBootTest(classes = {ThymeleafAutoConfiguration.class, GroupInvitationsTemplatesTest.Config.class})
class GroupInvitationsTemplatesTest {

    private static final MemberId INVITEE = new MemberId(UUID.randomUUID());
    private static final MemberId OWNER = new MemberId(UUID.randomUUID());
    private static final UUID GROUP = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    @TestConfiguration
    @Import({GroupInvitationsMapper.class, NotificationTypes.class, NotificationTypeRegistry.class,
            TestNotificationPropertiesConfiguration.class, NotificationRendering.class,
            GroupInvitationsLinkBuilder.class, NotificationMessageFactory.class,
            NotificationRenderer.class})
    static class Config {
        @Bean
        ThymeleafTemplateRenderer templateRenderer(TemplateEngine templateEngine) {
            return new ThymeleafTemplateRenderer(templateEngine);
        }

        @Bean
        GroupInvitationsHandler groupInvitationsHandler() {
            return new GroupInvitationsHandler();
        }
    }

    @MockitoBean
    private Members members;

    @Autowired
    private NotificationRendering renderer;

    @Autowired
    private GroupInvitationsHandler handler;

    @BeforeEach
    void knownMembers() {
        MemberDto invitee = MemberDtoBuilder.builder().memberId(INVITEE.uuid()).firstName("Jan").lastName("Novák")
                .build();
        MemberDto owner = MemberDtoBuilder.builder().memberId(OWNER.uuid()).firstName("Petr").lastName("Vedoucí")
                .build();
        when(members.findById(INVITEE)).thenReturn(Optional.of(invitee));
        when(members.findByIds(anyCollection())).thenReturn(Map.of(INVITEE, invitee, OWNER, owner));
    }

    private GroupInvitationNotification notification(boolean created) {
        return created
                ? handler.onInvitationCreated(GROUP, "Štafety", INVITEE, NOW).getFirst()
                : handler.onInvitationCancelled(GROUP, "Štafety", INVITEE, OWNER, "Moje důvody", NOW).getFirst();
    }

    static Stream<Arguments> channelsAndChanges() {
        return Stream.of(NotificationChannel.values())
                .flatMap(channel -> Stream.of(Arguments.of(channel, false), Arguments.of(channel, true)));
    }

    @ParameterizedTest(name = "{0}, created={1}")
    @MethodSource("channelsAndChanges")
    @DisplayName("names the member and the group")
    void texts(NotificationChannel channel, boolean created) {
        RenderedNotification rendered = renderer.render(notification(created), channel);

        assertThat(rendered.title()).contains("Štafety");
        assertThat(rendered.text()).contains("Jan Novák").contains("Štafety")
                .contains(created ? "Pozvánka do skupiny" : "byla zrušena");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("channelsAndReasonVisibility")
    @DisplayName("reason of a cancellation is in feed and e-mail, never in push")
    void reasonVisibility(NotificationChannel channel, boolean reasonShown) {
        RenderedNotification rendered = renderer.render(notification(false), channel);

        assertThat(rendered.text().contains("Moje důvody")).isEqualTo(reasonShown);
    }

    static Stream<Arguments> channelsAndReasonVisibility() {
        return Stream.of(Arguments.of(NotificationChannel.FEED, true), Arguments.of(NotificationChannel.EMAIL, true),
                Arguments.of(NotificationChannel.PUSH, false));
    }

    @Test
    @DisplayName("e-mail links to the group list with the pending invitations")
    void emailLink() {
        RenderedNotification rendered = renderer.render(notification(false), NotificationChannel.EMAIL);

        assertThat(rendered.text()).contains("href=\"https://klabis.example.org/groups\"");
    }

    @Test
    @DisplayName("all six templates exist")
    void templatesExist() {
        assertThat(NotificationRenderer.missingTemplates(handler.type())).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("channels")
    @DisplayName("deletion names the stored group name")
    void deletionTexts(NotificationChannel channel) {
        GroupInvitationNotification notification = handler.onGroupDeleted(GROUP, "Štafety", Set.of(INVITEE), NOW)
                .getFirst();

        RenderedNotification rendered = renderer.render(notification, channel);

        assertThat(rendered.title()).contains("Štafety");
        assertThat(rendered.text()).contains("Štafety").contains("skupina byla zrušena");
    }

    static Stream<NotificationChannel> channels() {
        return Stream.of(NotificationChannel.values());
    }
}

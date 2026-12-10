package com.klabis.notifications.infrastructure.types;

import com.klabis.common.templating.ThymeleafTemplateRenderer;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.GroupChangeNotification;
import com.klabis.notifications.domain.GroupChangesHandler;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.infrastructure.rendering.NotificationMessageFactory;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.infrastructure.rendering.RenderedNotification;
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

@DisplayName("group-changes templates")
@SpringBootTest(classes = {ThymeleafAutoConfiguration.class, GroupChangesTemplatesTest.Config.class})
class GroupChangesTemplatesTest {

    private static final MemberId INVITEE = new MemberId(UUID.randomUUID());
    private static final MemberId OWNER = new MemberId(UUID.randomUUID());
    private static final UUID GROUP = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");
    private static final String AUTOMATIC_WORDING = "Pozvánka zanikla, protože člen byl deaktivován";

    @TestConfiguration
    @Import({GroupChangesMapper.class, NotificationTypeRegistry.class, NotificationMessageFactory.class,
            NotificationRenderer.class})
    static class Config {
        @Bean
        ThymeleafTemplateRenderer templateRenderer(TemplateEngine templateEngine) {
            return new ThymeleafTemplateRenderer(templateEngine);
        }

        @Bean
        GroupChangesHandler groupChangesHandler() {
            return new GroupChangesHandler();
        }
    }

    @MockitoBean
    private Members members;

    @Autowired
    private NotificationRenderer renderer;

    @Autowired
    private GroupChangesHandler handler;

    @BeforeEach
    void knownMembers() {
        MemberDto invitee = MemberDtoBuilder.builder().memberId(INVITEE.uuid()).firstName("Jan").lastName("Novák")
                .build();
        MemberDto owner = MemberDtoBuilder.builder().memberId(OWNER.uuid()).firstName("Petr").lastName("Vedoucí")
                .build();
        when(members.findById(INVITEE)).thenReturn(Optional.of(invitee));
        when(members.findByIds(anyCollection())).thenReturn(Map.of(INVITEE, invitee, OWNER, owner));
    }

    private GroupChangeNotification notification(boolean automatic) {
        return handler.onInvitationCancelled(GROUP, "Štafety", INVITEE, automatic ? null : OWNER,
                "Moje důvody", Set.of(new MemberId(UUID.randomUUID()), OWNER),
                NOW).getFirst();
    }

    static Stream<Arguments> channelsAndChanges() {
        return Stream.of(NotificationChannel.values())
                .flatMap(channel -> Stream.of(Arguments.of(channel, false), Arguments.of(channel, true)));
    }

    @ParameterizedTest(name = "{0}, automatic={1}")
    @MethodSource("channelsAndChanges")
    @DisplayName("names the member and the group; the automatic cancellation has fixed wording and no stored reason")
    void texts(NotificationChannel channel, boolean automatic) {
        RenderedNotification rendered = renderer.render(notification(automatic), channel, "https://klabis.example.org");

        assertThat(rendered.title()).contains("Štafety");
        assertThat(rendered.text()).contains("Jan Novák");
        if (automatic) {
            assertThat(rendered.text()).contains(AUTOMATIC_WORDING).doesNotContain("Moje důvody");
        } else {
            assertThat(rendered.text()).doesNotContain(AUTOMATIC_WORDING).contains("byla zrušena");
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("channelsAndReasonVisibility")
    @DisplayName("reason of a manual cancellation is in feed and e-mail, never in push")
    void reasonVisibility(NotificationChannel channel, boolean reasonShown) {
        RenderedNotification rendered = renderer.render(notification(false), channel, "https://klabis.example.org");

        assertThat(rendered.text().contains("Moje důvody")).isEqualTo(reasonShown);
    }

    static Stream<Arguments> channelsAndReasonVisibility() {
        return Stream.of(Arguments.of(NotificationChannel.FEED, true), Arguments.of(NotificationChannel.EMAIL, true),
                Arguments.of(NotificationChannel.PUSH, false));
    }

    private GroupChangeNotification answered(boolean accepted) {
        Set<MemberId> owners = Set.of(OWNER);
        return accepted
                ? handler.onInvitationAccepted(GROUP, "Štafety", INVITEE, owners, NOW).getFirst()
                : handler.onInvitationRejected(GROUP, "Štafety", INVITEE, OWNER, "Moje důvody", owners, NOW)
                        .getFirst();
    }

    static Stream<Arguments> channelsAndAnswers() {
        return Stream.of(NotificationChannel.values())
                .flatMap(channel -> Stream.of(Arguments.of(channel, true), Arguments.of(channel, false)));
    }

    @ParameterizedTest(name = "{0}, accepted={1}")
    @MethodSource("channelsAndAnswers")
    @DisplayName("names the member and the group for an accepted and a rejected invitation")
    void answerTexts(NotificationChannel channel, boolean accepted) {
        RenderedNotification rendered = renderer.render(answered(accepted), channel, "https://klabis.example.org");

        assertThat(rendered.title()).contains("Štafety").contains(accepted ? "přijata" : "odmítnuta");
        assertThat(rendered.text()).contains("Jan Novák").contains(accepted ? "přijal(a)" : "odmítl(a)");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("channelsAndReasonVisibility")
    @DisplayName("reason of a rejection is in feed and e-mail, never in push")
    void rejectionReasonVisibility(NotificationChannel channel, boolean reasonShown) {
        RenderedNotification rendered = renderer.render(answered(false), channel, "https://klabis.example.org");

        assertThat(rendered.text().contains("Moje důvody")).isEqualTo(reasonShown);
    }

    @Test
    @DisplayName("e-mail links to the group detail")
    void emailLink() {
        RenderedNotification rendered = renderer.render(notification(false), NotificationChannel.EMAIL,
                "https://klabis.example.org");

        assertThat(rendered.text()).contains("href=\"https://klabis.example.org/groups/" + GROUP + "\"");
    }

    private GroupChangeNotification membershipChange(boolean removed) {
        return removed
                ? handler.onMemberRemoved(GROUP, "Štafety", INVITEE, null, "Moje důvody", Set.of(OWNER), NOW).stream()
                        .filter(n -> n.getRecipient().equals(OWNER.toUserId())).findFirst().orElseThrow()
                : handler.onMemberLeft(GROUP, "Štafety", INVITEE, "Moje důvody", Set.of(OWNER), NOW).getFirst();
    }

    @ParameterizedTest(name = "{0}, removed={1}")
    @MethodSource("channelsAndAnswers")
    @DisplayName("names the member and the group for a removed and a left member; reason only in feed and e-mail")
    void membershipTexts(NotificationChannel channel, boolean removed) {
        RenderedNotification rendered = renderer.render(membershipChange(removed), channel,
                "https://klabis.example.org");

        assertThat(rendered.title()).contains("Štafety");
        assertThat(rendered.text()).contains("Jan Novák").contains("Štafety")
                .contains(removed ? "odebrán(a)" : "opustil(a)");
        assertThat(rendered.text().contains("Moje důvody")).isEqualTo(channel != NotificationChannel.PUSH);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("channelsAndReasonVisibility")
    @DisplayName("the removed member is addressed in second person, reason only in feed and e-mail")
    void removedMemberIsAddressedDirectly(NotificationChannel channel, boolean reasonShown) {
        GroupChangeNotification forRemoved = handler
                .onMemberRemoved(GROUP, "Štafety", INVITEE, OWNER, "Moje důvody", Set.of(OWNER), NOW).stream()
                .filter(n -> n.getRecipient().equals(INVITEE.toUserId())).findFirst().orElseThrow();

        RenderedNotification rendered = renderer.render(forRemoved, channel, "https://klabis.example.org");

        assertThat(rendered.text()).contains("Byl(a) jste odebrán(a) ze skupiny").doesNotContain("Jan Novák");
        assertThat(rendered.text().contains("Moje důvody")).isEqualTo(reasonShown);
    }

    @Test
    @DisplayName("e-mail about a removal links to the group list for the removed member and to the group detail for owners, about leaving to the group detail")
    void membershipLinks() {
        GroupChangeNotification forRemoved = handler
                .onMemberRemoved(GROUP, "Štafety", INVITEE, null, "Moje důvody", Set.of(OWNER), NOW).stream()
                .filter(n -> n.getRecipient().equals(INVITEE.toUserId())).findFirst().orElseThrow();
        assertThat(renderer.render(forRemoved, NotificationChannel.EMAIL, "https://klabis.example.org")
                .text()).contains("href=\"https://klabis.example.org/groups\"");
        assertThat(renderer.render(membershipChange(true), NotificationChannel.EMAIL, "https://klabis.example.org")
                .text()).contains("href=\"https://klabis.example.org/groups/" + GROUP + "\"");
        assertThat(renderer.render(membershipChange(false), NotificationChannel.EMAIL, "https://klabis.example.org")
                .text()).contains("href=\"https://klabis.example.org/groups/" + GROUP + "\"");
    }

    @ParameterizedTest(name = "{0}, promoted={1}")
    @MethodSource("channelsAndAnswers")
    @DisplayName("tells the affected person in second person that they became owner or returned to members")
    void ownershipTexts(NotificationChannel channel, boolean promoted) {
        GroupChangeNotification notification = (promoted
                ? handler.onOwnerPromoted(GROUP, "Štafety", INVITEE, OWNER, NOW)
                : handler.onOwnerReturnedToMembers(GROUP, "Štafety", INVITEE, OWNER, NOW)).getFirst();

        RenderedNotification rendered = renderer.render(notification, channel, "https://klabis.example.org");

        assertThat(rendered.title()).contains("Štafety");
        assertThat(rendered.text()).contains(promoted
                        ? "Byl(a) jste jmenován(a) vedoucím skupiny"
                        : "Byl(a) jste vrácen(a) mezi členy skupiny")
                .contains("Štafety").doesNotContain("Jan Novák");
    }

    @Test
    @DisplayName("all six templates exist")
    void templatesExist() {
        assertThat(NotificationRenderer.missingTemplates(handler.type())).isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("channels")
    @DisplayName("deletion names the stored group name and no member")
    void deletionTexts(NotificationChannel channel) {
        GroupChangeNotification notification = handler
                .onGroupDeleted(GROUP, "Štafety", null, Set.of(OWNER), Set.of(), NOW).getFirst();

        RenderedNotification rendered = renderer.render(notification, channel, "https://klabis.example.org");

        assertThat(rendered.title()).contains("Štafety");
        assertThat(rendered.text()).contains("Skupina").contains("Štafety").contains("byla zrušena");
    }

    static Stream<NotificationChannel> channels() {
        return Stream.of(NotificationChannel.values());
    }

    @Test
    @DisplayName("e-mail about a deletion links to the group list")
    void deletionLink() {
        GroupChangeNotification notification = handler
                .onGroupDeleted(GROUP, "Štafety", null, Set.of(OWNER), Set.of(), NOW).getFirst();

        assertThat(renderer.render(notification, NotificationChannel.EMAIL, "https://klabis.example.org").text())
                .contains("href=\"https://klabis.example.org/groups\"");
    }
}

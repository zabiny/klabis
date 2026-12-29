package com.klabis.notifications.application;

import com.klabis.common.ClubProperties;
import com.klabis.common.email.EmailComposer;
import com.klabis.common.email.EmailMessage;
import com.klabis.common.email.EmailProperties;
import com.klabis.common.email.EmailService;
import com.klabis.common.templating.ThymeleafTemplateRenderer;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.TestNotificationPropertiesConfiguration;
import com.klabis.notifications.domain.GroupChangesHandler;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.infrastructure.rendering.GroupChangesLinkBuilder;
import com.klabis.notifications.infrastructure.rendering.NotificationMessageFactory;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("notification e-mail built from the real templates")
@SpringJUnitConfig(NotificationEmailTest.Config.class)
class NotificationEmailTest {

    private static final MemberId MEMBER = new MemberId(UUID.randomUUID());
    private static final MemberId OWNER = new MemberId(UUID.randomUUID());
    private static final UUID GROUP = UUID.randomUUID();

    @TestConfiguration
    @Import({GroupChangesMapper.class, NotificationTypes.class, NotificationTypeRegistry.class,
            TestNotificationPropertiesConfiguration.class, NotificationRendering.class, GroupChangesLinkBuilder.class,
            NotificationMessageFactory.class, NotificationRenderer.class})
    static class Config {
        @Bean
        ThymeleafTemplateRenderer templateRenderer() {
            return new ThymeleafTemplateRenderer();
        }

        @Bean
        GroupChangesHandler groupChangesHandler() {
            return new GroupChangesHandler();
        }
    }

    @MockitoBean
    private Members members;

    @Autowired
    private NotificationRendering rendering;
    @Autowired
    private NotificationTypes types;
    @Autowired
    private ThymeleafTemplateRenderer templateRenderer;
    @Autowired
    private NotificationProperties properties;

    @Test
    @DisplayName("escapes markup in group and member names and links the page only through the button")
    void escapesNames() {
        MemberDto member = MemberDtoBuilder.builder().memberId(MEMBER.uuid())
                .firstName("<b>Jan</b>").lastName("Novák").email("jan@example.org").build();
        MemberDto owner = MemberDtoBuilder.builder().memberId(OWNER.uuid())
                .firstName("Eva").lastName("Malá").email("eva@example.org").build();
        when(members.findById(OWNER)).thenReturn(Optional.of(owner));
        when(members.findById(MEMBER)).thenReturn(Optional.of(member));
        when(members.findByIds(anyCollection())).thenReturn(Map.of(MEMBER, member, OWNER, owner));
        Notification notification = new GroupChangesHandler()
                .onMemberRemoved(GROUP, "<script>x</script>", MEMBER, null, null, Set.of(OWNER), Instant.now())
                .stream().filter(n -> n.getRecipient().equals(OWNER.toUserId())).findFirst().orElseThrow();

        EmailMessage message = deliver(notification);

        String pageUrl = TestNotificationPropertiesConfiguration.BASE_URL + "/groups/" + GROUP;
        assertThat(message.htmlBody())
                .doesNotContain("<script>")
                .doesNotContain("<b>")
                .contains("&lt;script&gt;x&lt;/script&gt;")
                .contains("&lt;b&gt;Jan&lt;/b&gt; Novák");
        assertThat(message.htmlBody())
                .containsPattern("<a[^>]*href=\"" + pageUrl + "\"[^>]*>Otevřít v Klabisu</a>")
                .containsPattern("<a[^>]*>" + pageUrl + "</a>");
        assertThat(rendering.renderText(notification, NotificationChannel.EMAIL))
                .doesNotContain("<a ")
                .doesNotContain(pageUrl);
        assertThat(message.textBody()).contains("<b>Jan</b> Novák byl(a) odebrán(a)", pageUrl);
    }

    @ParameterizedTest
    @ValueSource(strings = {"capacity-reached", "group-changes", "group-invitations", "negative-balance",
            "registrations-by-others", "training-group-placement"})
    @DisplayName("e-mail templates carry no link of their own, the layout adds the button, and escape their variables")
    void templatesHaveNoLink(String type) throws IOException {
        String template = new ClassPathResource("templates/notifications/" + type + "/email-text.html")
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(template)
                .doesNotContain("<a ")
                .doesNotContain("th:utext");
    }

    private EmailMessage deliver(Notification notification) {
        NotificationRepository repository = mock(NotificationRepository.class);
        when(repository.findOne(any(NotificationFilter.class))).thenReturn(Optional.of(notification));
        NotificationPreferencesRepository preferences = mock(NotificationPreferencesRepository.class);
        when(preferences.findByUser(any())).thenReturn(Optional.empty());
        EmailService emailService = mock(EmailService.class);
        ClubProperties club = new ClubProperties();
        club.setName("SK Klub");
        EmailComposer composer = new EmailComposer(templateRenderer, club,
                EmailProperties.withFrom("noreply@klabis.cz"));
        NotificationDeliveryService service = new NotificationDeliveryService(repository, preferences, types, members,
                mock(LegalGuardians.class), rendering, composer, emailService, properties,
                mock(PushNotifications.class), mock(NotificationDevicesPort.class));

        service.deliver(notification.getId(), NotificationChannel.EMAIL);

        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailService).send(captor.capture());
        return captor.getValue();
    }
}

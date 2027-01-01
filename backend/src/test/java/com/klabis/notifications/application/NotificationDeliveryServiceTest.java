package com.klabis.notifications.application;

import com.klabis.common.ClubProperties;
import com.klabis.common.email.EmailComposer;
import com.klabis.common.email.EmailMessage;
import com.klabis.common.email.EmailProperties;
import com.klabis.common.email.EmailService;
import com.klabis.common.templating.ThymeleafTemplateRenderer;
import com.klabis.common.users.UserId;
import com.klabis.members.LegalGuardianContactDto;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.NotificationDeviceTestDataBuilder;
import com.klabis.notifications.domain.GroupChangesHandler;
import com.klabis.notifications.domain.GroupInvitationsHandler;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationCategory;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.domain.NotificationDevice;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationPreferences;
import com.klabis.notifications.domain.NotificationPreferencesRepository;
import com.klabis.notifications.domain.NotificationRepository;
import com.klabis.notifications.domain.TestNotification;
import com.klabis.notifications.domain.TestNotificationHandler;
import com.klabis.notifications.infrastructure.types.TestNotificationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
@DisplayName("NotificationDeliveryService")
class NotificationDeliveryServiceTest {

    private static final String CONTENT_TEMPLATE = "templates/notifications/test-notification/email-text.html";
    private static final UserId USER = new UserId(UUID.randomUUID());
    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");
    private static final String RENDERED_EMAIL = "<p>Telo</p>";
    private static final RenderedNotification RENDERED_FEED =
            new RenderedNotification("Titulek zprávy", "Text zprávy", "/test-targets/1");
    private static final String PAGE_URL = "https://klabis.example.org/test-targets/1";
    private static final String SETTINGS_URL = "https://klabis.example.org/settings/notifications";
    private static final RenderedNotification RENDERED_PUSH = new RenderedNotification("Titulek", "Text", "/test-targets/1");

    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private NotificationPreferencesRepository preferencesRepository;
    @Mock
    private NotificationTemplateRendering templates;
    @Mock
    private Members members;
    @Mock
    private LegalGuardians legalGuardians;
    @Mock
    private EmailService emailService;
    @Mock
    private PushNotifications pushNotifications;
    @Mock
    private NotificationDevicesPort devicesPort;

    private TestNotification notification;
    private NotificationDeliveryService service;

    @BeforeEach
    void setUp() {
        notification = TestNotification.forSelf(USER, NOW);
        lenient().when(notificationRepository.findOne(any(NotificationFilter.class))).thenReturn(Optional.of(notification));
        lenient().when(preferencesRepository.findByUser(any())).thenReturn(Optional.empty());
        service = serviceWith(List.of(new TestNotificationHandler()));
    }

    private NotificationDeliveryService serviceWith(List<com.klabis.notifications.domain.NotificationTypeHandler<?>> handlers) {
        return new NotificationDeliveryService(notificationRepository, preferencesRepository,
                new NotificationTypes(handlers), members,
                legalGuardians, rendering(), emailComposer(), emailService,
                new NotificationProperties("https://klabis.example.org/", Duration.ofDays(90)),
                pushNotifications, devicesPort);
    }

    private NotificationRendering rendering() {
        NotificationTypes types = new NotificationTypes(List.of(
                new TestNotificationHandler(), new GroupInvitationsHandler(), new GroupChangesHandler()));
        NotificationTypeRegistry registry = new NotificationTypeRegistry(types, List.of(
                new TestNotificationMapper(), new GroupInvitationsMapper(members), new GroupChangesMapper(members)));
        return new NotificationRendering(registry, members, templates);
    }

    private static EmailComposer emailComposer() {
        ClubProperties club = new ClubProperties();
        club.setName("SK Klub");
        EmailProperties email = EmailProperties.withFrom("noreply@klabis.cz");
        email.setBaseUrl("https://klabis.example.org");
        return new EmailComposer(new ThymeleafTemplateRenderer(), club, email);
    }

    private void emailRendering(Notification delivered) {
        emailRendering(delivered, RENDERED_FEED);
    }

    private void emailRendering(Notification delivered, RenderedNotification feed) {
        when(templates.renderTitle(eq(delivered), eq(NotificationChannel.EMAIL), any())).thenReturn("Predmet");
        when(templates.render(eq(delivered), eq(NotificationChannel.FEED), any())).thenReturn(feed);
        when(templates.renderText(eq(delivered), eq(NotificationChannel.EMAIL), any())).thenReturn(RENDERED_EMAIL);
        when(templates.emailTextTemplate(delivered.getType())).thenReturn(CONTENT_TEMPLATE);
    }

    private EmailMessage sentEmail() {
        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailService).send(captor.capture());
        return captor.getValue();
    }

    private void switchOff(UserId owner, boolean pushOff, boolean emailOff) {
        NotificationPreferences preferences = NotificationPreferences.forUser(owner);
        preferences.apply(NotificationCategory.FINANCE, !pushOff, !emailOff);
        lenient().when(preferencesRepository.findByUser(owner)).thenReturn(Optional.of(preferences));
    }

    private void memberWithEmail(String email) {
        MemberDto member = MemberDtoBuilder.builder().memberId(USER.uuid()).email(email).build();
        when(members.findById(MemberId.fromUserId(USER))).thenReturn(Optional.of(member));
    }

    @Test
    @DisplayName("rejects the feed channel, which is not delivered")
    void rejectsFeed() {
        assertThatThrownBy(() -> service.deliver(notification.getId(), NotificationChannel.FEED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("feed");

        verifyNoInteractions(notificationRepository, emailService, pushNotifications);
    }

    @ParameterizedTest
    @EnumSource(value = NotificationChannel.class, names = "FEED", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("skips a notification whose type has no registered handler")
    void unknownType(NotificationChannel channel) {
        serviceWith(List.of()).deliver(notification.getId(), channel);

        verifyNoInteractions(emailService, pushNotifications, templates, devicesPort);
    }

    @ParameterizedTest
    @EnumSource(value = NotificationChannel.class, names = "FEED", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("skips a notification that no longer exists")
    void missingNotification(NotificationChannel channel) {
        when(notificationRepository.findOne(any(NotificationFilter.class))).thenReturn(Optional.empty());

        service.deliver(notification.getId(), channel);

        verifyNoInteractions(emailService, pushNotifications, templates, devicesPort);
    }

    @ParameterizedTest
    @EnumSource(value = NotificationChannel.class, names = "FEED", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("a failing notification lookup does not propagate")
    void failingLookup(NotificationChannel channel) {
        when(notificationRepository.findOne(any(NotificationFilter.class))).thenThrow(new IllegalStateException("db down"));

        assertThatCode(() -> service.deliver(notification.getId(), channel))
                .doesNotThrowAnyException();
    }

    @Nested
    @DisplayName("category settings")
    class CategorySettings {

        private final MemberId member = MemberId.fromUserId(USER);
        private final Notification invitation = new GroupInvitationsHandler()
                .onInvitationCreated(UUID.randomUUID(), "Skupina", member, NOW).getFirst();
        private final Notification change = new GroupChangesHandler()
                .onOwnerPromoted(UUID.randomUUID(), "Skupina", member, null, NOW).getFirst();

        private void deliver(Notification delivered, NotificationChannel channel) {
            when(notificationRepository.findOne(any(NotificationFilter.class))).thenReturn(Optional.of(delivered));
            serviceWith(List.of(new GroupInvitationsHandler(), new GroupChangesHandler(), new TestNotificationHandler()))
                    .deliver(delivered.getId(), channel);
        }

        @ParameterizedTest
        @EnumSource(value = NotificationChannel.class, names = "FEED", mode = EnumSource.Mode.EXCLUDE)
        @DisplayName("one switch of Skupiny covers invitations and group changes")
        void oneSwitchCoversGroupNotifications(NotificationChannel channel) {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.apply(NotificationCategory.GROUPS, false, false);
            when(preferencesRepository.findByUser(USER)).thenReturn(Optional.of(preferences));

            deliver(invitation, channel);
            deliver(change, channel);

            verifyNoInteractions(emailService, pushNotifications, templates);
        }

        @Test
        @DisplayName("switching Skupiny off leaves other categories alone")
        void otherCategoriesUnaffected() {
            NotificationPreferences preferences = NotificationPreferences.forUser(USER);
            preferences.apply(NotificationCategory.GROUPS, false, false);
            when(preferencesRepository.findByUser(USER)).thenReturn(Optional.of(preferences));
            memberWithEmail("jan@example.org");
            emailRendering(notification);

            deliver(notification, NotificationChannel.EMAIL);

            verify(emailService).send(any());
        }

        @Test
        @DisplayName("a group change is e-mailed by default, as the category Skupiny has e-mail on")
        void groupChangeEmailedByDefault() {
            memberWithEmail("jan@example.org");
            emailRendering(change);

            deliver(change, NotificationChannel.EMAIL);

            verify(emailService).send(any());
        }
    }

    @Nested
    @DisplayName("e-mail")
    class Email {

        @Test
        @DisplayName("sends the e-mail to the recipient's address, in the common layout with the rendered content")
        void sendsToRecipient() {
            memberWithEmail("jan@example.org");
            emailRendering(notification);

            service.deliver(notification.getId(), NotificationChannel.EMAIL);

            EmailMessage message = sentEmail();
            assertThat(message.to()).isEqualTo("jan@example.org");
            assertThat(message.subject()).isEqualTo("Predmet");
            assertThat(message.htmlBody())
                    .contains("Titulek zprávy", "<p>Telo</p>")
                    .containsPattern("<a[^>]*href=\"" + PAGE_URL + "\"[^>]*>Otevřít v Klabisu</a>")
                    .containsPattern("<a[^>]*href=\"" + SETTINGS_URL + "\"[^>]*>Nastavení notifikací</a>");
        }

        @Test
        @DisplayName("has a plain-text version with title, text, page address and settings link")
        void plainTextVersion() {
            memberWithEmail("jan@example.org");
            emailRendering(notification);

            service.deliver(notification.getId(), NotificationChannel.EMAIL);

            assertThat(sentEmail().textBody()).containsSubsequence(
                    "Titulek zprávy", "Text zprávy", "Otevřít v Klabisu: " + PAGE_URL,
                    "Nastavení notifikací: " + SETTINGS_URL);
        }

        @Test
        @DisplayName("sends the plain text only when the HTML content cannot be rendered")
        void plainTextWhenHtmlFails(CapturedOutput output) {
            memberWithEmail("jan@example.org");
            when(templates.renderTitle(eq(notification), eq(NotificationChannel.EMAIL), any())).thenReturn("Predmet");
            when(templates.render(eq(notification), eq(NotificationChannel.FEED), any())).thenReturn(RENDERED_FEED);
            when(templates.renderText(eq(notification), eq(NotificationChannel.EMAIL), any()))
                    .thenThrow(new IllegalStateException("Cannot render for jan@example.org"));
            when(templates.emailTextTemplate(notification.getType())).thenReturn(CONTENT_TEMPLATE);

            service.deliver(notification.getId(), NotificationChannel.EMAIL);

            EmailMessage message = sentEmail();
            assertThat(message.hasHtmlBody()).isFalse();
            assertThat(message.textBody()).contains("Titulek zprávy", "Text zprávy", PAGE_URL, SETTINGS_URL);
            assertThat(output).contains("ERROR", CONTENT_TEMPLATE)
                    .doesNotContain("jan@example.org");
        }

        @Test
        @DisplayName("has no button when the notification has no target page")
        void noButtonWithoutTargetPage() {
            memberWithEmail("jan@example.org");
            emailRendering(notification, new RenderedNotification("Titulek zprávy", "Text zprávy", null));

            service.deliver(notification.getId(), NotificationChannel.EMAIL);

            EmailMessage message = sentEmail();
            assertThat(message.htmlBody())
                    .doesNotContain("Otevřít v Klabisu")
                    .contains(SETTINGS_URL);
            assertThat(message.textBody())
                    .doesNotContain("Otevřít v Klabisu")
                    .contains(SETTINGS_URL);
        }

        @Test
        @DisplayName("a minor addressee with an own e-mail address receives the e-mail")
        void minorWithOwnEmail() {
            lenient().when(members.isMinor(MemberId.fromUserId(USER))).thenReturn(true);
            memberWithEmail("kuba@example.org");
            emailRendering(notification);

            service.deliver(notification.getId(), NotificationChannel.EMAIL);

            assertThat(sentEmail().to()).isEqualTo("kuba@example.org");
        }

        @Test
        @DisplayName("sends nothing when the addressee switched e-mail off")
        void emailOff() {
            switchOff(USER, false, true);

            service.deliver(notification.getId(), NotificationChannel.EMAIL);

            verifyNoInteractions(emailService, templates);
        }

        @Test
        @DisplayName("skips a recipient without an e-mail address")
        void noEmailAddress() {
            memberWithEmail(null);

            service.deliver(notification.getId(), NotificationChannel.EMAIL);

            verify(emailService, never()).send(any());
        }

        @Test
        @DisplayName("skips a recipient that is not a member")
        void notAMember() {
            when(members.findById(MemberId.fromUserId(USER))).thenReturn(Optional.empty());

            service.deliver(notification.getId(), NotificationChannel.EMAIL);

            verify(emailService, never()).send(any());
        }

        @Test
        @DisplayName("a failing renderer does not propagate")
        void failingRenderer() {
            memberWithEmail("jan@example.org");
            when(templates.render(eq(notification), eq(NotificationChannel.FEED), any())).thenThrow(new IllegalStateException("boom"));

            assertThatCode(() -> service.deliver(notification.getId(), NotificationChannel.EMAIL))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("logs a rendering failure with the type and without the exception message")
        void renderingFailureLogged(CapturedOutput output) {
            memberWithEmail("jan@example.org");
            when(templates.render(eq(notification), eq(NotificationChannel.FEED), any()))
                    .thenThrow(new IllegalStateException("Cannot render for Jan Novák"));

            service.deliver(notification.getId(), NotificationChannel.EMAIL);

            assertThat(output).contains("ERROR", "test-notification", IllegalStateException.class.getName())
                    .doesNotContain("Novák");
        }

        @Test
        @DisplayName("a failing e-mail service does not propagate")
        void failingEmailService() {
            memberWithEmail("jan@example.org");
            emailRendering(notification);
            doThrow(new IllegalStateException("smtp down")).when(emailService).send(any());

            assertThatCode(() -> service.deliver(notification.getId(), NotificationChannel.EMAIL))
                    .doesNotThrowAnyException();
        }

        @Nested
        @DisplayName("guardian copy of a minor's notification")
        class GuardianCopy {

            private final UserId guardian = new UserId(UUID.randomUUID());
            private TestNotification copy;

            @BeforeEach
            void setUpCopy() {
                copy = (TestNotification) notification.copyFor(guardian);
                when(notificationRepository.findOne(any(NotificationFilter.class))).thenReturn(Optional.of(copy));
                lenient().when(members.isMinor(MemberId.fromUserId(USER))).thenReturn(true);
            }

            @Test
            @DisplayName("goes to the guardian's address resolved through the minor's guardians, also for a non-member")
            void sentToGuardianAddress() {
                when(legalGuardians.guardiansOf(MemberId.fromUserId(USER))).thenReturn(List.of(
                        new LegalGuardianContactDto(new UserId(UUID.randomUUID()), "Jiný", "Rodič", "other@example.org"),
                        new LegalGuardianContactDto(guardian, "Eva", "Svobodová", "eva@example.org")));
                emailRendering(copy);

                service.deliver(copy.getId(), NotificationChannel.EMAIL);

                assertThat(sentEmail().to()).isEqualTo("eva@example.org");
            }

            @Test
            @DisplayName("is sent although the guardian's own settings switched e-mail off, when the minor's allow it")
            void guardianOwnSettingsIgnored() {
                switchOff(guardian, false, true);
                when(legalGuardians.guardiansOf(MemberId.fromUserId(USER))).thenReturn(List.of(
                        new LegalGuardianContactDto(guardian, "Eva", "Svobodová", "eva@example.org")));
                emailRendering(copy);

                service.deliver(copy.getId(), NotificationChannel.EMAIL);

                verify(emailService).send(any());
            }

            @Test
            @DisplayName("is not sent when the minor switched e-mail off")
            void minorSettingsOff() {
                switchOff(USER, false, true);
                lenient().when(legalGuardians.guardiansOf(MemberId.fromUserId(USER))).thenReturn(List.of(
                        new LegalGuardianContactDto(guardian, "Eva", "Svobodová", "eva@example.org")));

                service.deliver(copy.getId(), NotificationChannel.EMAIL);

                verifyNoInteractions(emailService, templates);
            }

            @Test
            @DisplayName("is skipped when the recipient is no longer a guardian of the addressee")
            void formerGuardian() {
                when(legalGuardians.guardiansOf(MemberId.fromUserId(USER))).thenReturn(List.of());

                service.deliver(copy.getId(), NotificationChannel.EMAIL);

                verify(emailService, never()).send(any());
            }
        }
    }

    @Nested
    @DisplayName("push")
    class Push {

        private final NotificationDevice first = NotificationDeviceTestDataBuilder.aDevice().withOwner(USER).build();
        private final NotificationDevice second = NotificationDeviceTestDataBuilder.aDevice().withOwner(USER).build();
        private final PushMessage message = new PushMessage("Titulek", "Text", "/test-targets/1");

        private void devicesOf(UserId owner, NotificationDevice... devices) {
            lenient().when(devicesPort.listDevices(owner)).thenReturn(List.of(devices));
            lenient().when(pushNotifications.send(any(), any())).thenReturn(PushResult.DELIVERED);
        }

        @Test
        @DisplayName("sends the rendered push with the page path as target to every device of the recipient")
        void sendsToAllDevices() {
            devicesOf(USER, first, second);
            when(templates.render(eq(notification), eq(NotificationChannel.PUSH), any())).thenReturn(RENDERED_PUSH);

            service.deliver(notification.getId(), NotificationChannel.PUSH);

            verify(pushNotifications).send(first, message);
            verify(pushNotifications).send(second, message);
            verify(devicesPort, never()).forgetEndpoint(any());
        }

        @Test
        @DisplayName("forgets the endpoint of a device the push service no longer knows")
        void forgetsGoneDevice() {
            devicesOf(USER, first, second);
            when(pushNotifications.send(first, message)).thenReturn(PushResult.GONE);
            when(templates.render(eq(notification), eq(NotificationChannel.PUSH), any())).thenReturn(RENDERED_PUSH);

            service.deliver(notification.getId(), NotificationChannel.PUSH);

            verify(devicesPort).forgetEndpoint(first.getEndpoint());
            verify(devicesPort, never()).forgetEndpoint(second.getEndpoint());
        }

        @ParameterizedTest
        @EnumSource(value = PushResult.class, names = "GONE", mode = EnumSource.Mode.EXCLUDE)
        @DisplayName("keeps the device for any other outcome")
        void keepsDevice(PushResult result) {
            devicesOf(USER, first);
            when(pushNotifications.send(first, message)).thenReturn(result);
            when(templates.render(eq(notification), eq(NotificationChannel.PUSH), any())).thenReturn(RENDERED_PUSH);

            service.deliver(notification.getId(), NotificationChannel.PUSH);

            verify(devicesPort, never()).forgetEndpoint(any());
        }

        @Test
        @DisplayName("sends nothing when the addressee switched push off")
        void pushOff() {
            switchOff(USER, true, false);

            service.deliver(notification.getId(), NotificationChannel.PUSH);

            verifyNoInteractions(pushNotifications, templates, devicesPort);
        }

        @Test
        @DisplayName("sends nothing to a minor addressee's own devices, even with push on")
        void minorGetsNoPush() {
            when(members.isMinor(MemberId.fromUserId(USER))).thenReturn(true);

            service.deliver(notification.getId(), NotificationChannel.PUSH);

            verifyNoInteractions(pushNotifications, templates, devicesPort);
        }

        @Test
        @DisplayName("adult addressee: push follows the type default when there are no stored settings")
        void defaultsApply() {
            devicesOf(USER, first);
            when(templates.render(eq(notification), eq(NotificationChannel.PUSH), any())).thenReturn(RENDERED_PUSH);

            service.deliver(notification.getId(), NotificationChannel.PUSH);

            verify(pushNotifications).send(first, message);
        }

        @Test
        @DisplayName("a failing renderer does not propagate")
        void failingRenderer() {
            when(templates.render(eq(notification), eq(NotificationChannel.PUSH), any())).thenThrow(new IllegalStateException("boom"));

            assertThatCode(() -> service.deliver(notification.getId(), NotificationChannel.PUSH))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("a failing push sender does not propagate")
        void failingSender() {
            devicesOf(USER, first);
            when(pushNotifications.send(any(), any())).thenThrow(new IllegalStateException("boom"));
            when(templates.render(eq(notification), eq(NotificationChannel.PUSH), any())).thenReturn(RENDERED_PUSH);

            assertThatCode(() -> service.deliver(notification.getId(), NotificationChannel.PUSH))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("a failing device lookup does not propagate")
        void failingDeviceLookup() {
            when(devicesPort.listDevices(USER)).thenThrow(new IllegalStateException("db down"));
            when(templates.render(eq(notification), eq(NotificationChannel.PUSH), any())).thenReturn(RENDERED_PUSH);

            assertThatCode(() -> service.deliver(notification.getId(), NotificationChannel.PUSH))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("sendTestPush sends the test message to every device of the user and forgets gone ones")
        void sendTestPush() {
            PushMessage testMessage = new PushMessage("Notifikace fungují",
                    "Na tomto zařízení budete dostávat oznámení z Klabisu.", "/settings/notifications");
            devicesOf(USER, first, second);
            when(pushNotifications.send(second, testMessage)).thenReturn(PushResult.GONE);

            service.sendTestPush(USER);

            verify(pushNotifications).send(first, testMessage);
            verify(devicesPort).forgetEndpoint(second.getEndpoint());
            verify(devicesPort, never()).forgetEndpoint(first.getEndpoint());
        }

        @Nested
        @DisplayName("guardian copy of a minor's notification")
        class GuardianCopy {

            private final UserId guardian = new UserId(UUID.randomUUID());
            private TestNotification copy;

            @BeforeEach
            void setUpCopy() {
                copy = (TestNotification) notification.copyFor(guardian);
                when(notificationRepository.findOne(any(NotificationFilter.class))).thenReturn(Optional.of(copy));
                lenient().when(members.isMinor(MemberId.fromUserId(USER))).thenReturn(true);
            }

            @Test
            @DisplayName("goes to the guardian's devices per the minor's settings, ignoring the guardian's own")
            void pushedPerMinorsSettings() {
                switchOff(guardian, true, false);
                NotificationDevice guardianDevice = NotificationDeviceTestDataBuilder.aDevice().withOwner(guardian).build();
                devicesOf(guardian, guardianDevice);
                when(legalGuardians.guardiansOf(MemberId.fromUserId(USER))).thenReturn(List.of(
                        new LegalGuardianContactDto(guardian, "Eva", "Svobodová", "eva@example.org")));
                when(templates.render(eq(copy), eq(NotificationChannel.PUSH), any())).thenReturn(RENDERED_PUSH);

                service.deliver(copy.getId(), NotificationChannel.PUSH);

                verify(pushNotifications).send(guardianDevice, message);
            }

            @Test
            @DisplayName("is not sent when the minor switched push off")
            void minorSettingsOff() {
                switchOff(USER, true, false);
                lenient().when(legalGuardians.guardiansOf(MemberId.fromUserId(USER))).thenReturn(List.of(
                        new LegalGuardianContactDto(guardian, "Eva", "Svobodová", "eva@example.org")));

                service.deliver(copy.getId(), NotificationChannel.PUSH);

                verifyNoInteractions(pushNotifications, templates, devicesPort);
            }

            @Test
            @DisplayName("goes to nobody when the recipient is no longer a guardian of the addressee")
            void formerGuardianGetsNoPush() {
                when(legalGuardians.guardiansOf(MemberId.fromUserId(USER))).thenReturn(List.of());

                service.deliver(copy.getId(), NotificationChannel.PUSH);

                verifyNoInteractions(pushNotifications, templates, devicesPort);
            }
        }
    }
}

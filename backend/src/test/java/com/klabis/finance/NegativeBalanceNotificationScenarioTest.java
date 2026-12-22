package com.klabis.finance;

import com.klabis.common.domain.Money;
import com.klabis.CleanupTestData;
import com.klabis.common.email.EmailService;
import com.klabis.common.users.UserId;
import com.klabis.finance.application.ChargePort;
import com.klabis.finance.application.ChargePort.ChargeCommand;
import com.klabis.members.domain.Member;
import com.klabis.members.legalguardian.application.LegalGuardianPort;
import com.klabis.members.legalguardian.application.LegalGuardianPort.GuardianInput;
import com.klabis.notifications.domain.NegativeBalanceNotification;
import com.klabis.notifications.domain.Notification;
import com.klabis.notifications.domain.NotificationFilter;
import com.klabis.notifications.domain.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@CleanupTestData
@DisplayName("Negative balance notification - from a finance charge to stored notifications")
class NegativeBalanceNotificationScenarioTest extends FinanceAccessIntegrationTestBase {

    @Autowired
    private LegalGuardianPort legalGuardianPort;
    @Autowired
    private ChargePort chargePort;
    @Autowired
    private NotificationRepository notificationRepository;
    @MockitoBean
    private EmailService emailService;

    private Member memberGuardian;
    private UserId extGuardian;
    private Member minor;
    private Member adult;

    @BeforeEach
    void membersWithAccounts() {
        memberGuardian = registerAdult("Jan", "Rodič");
        extGuardian = legalGuardianPort.register(
                new LegalGuardianPort.NewLegalGuardian("Eva", "Externí", unique("ext") + "@example.com",
                        "+420777111222")).guardian().getId();
        minor = registerMinor("Dítě", List.of(GuardianInput.existing(memberGuardian.getId().toUserId()),
                GuardianInput.existing(extGuardian)));
        adult = registerAdult("Petr", "Dospělý");
        awaitAccountsOf(minor, adult, memberGuardian);
    }

    private void charge(Member member, String amount) {
        chargePort.charge(new ChargeCommand(member.getId(), Money.ofCzk(new BigDecimal(amount)), LocalDate.now(), "charge",
                new UserId(UUID.randomUUID())));
    }

    private List<Notification> notificationsOf(UserId recipient) {
        return notificationRepository.findAll(NotificationFilter.all().withRecipient(recipient), PageRequest.of(0, 100)).getContent();
    }

    @Test
    @DisplayName("a charge of a minor below zero stores a notification for the minor and for both guardians")
    void minorAndGuardiansAreNotified() {
        charge(minor, "30");

        UserId minorUser = minor.getId().toUserId();
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(notificationsOf(minorUser)).hasSize(1);
            assertThat(notificationsOf(memberGuardian.getId().toUserId())).hasSize(1);
            assertThat(notificationsOf(extGuardian)).hasSize(1);
        });
        for (UserId recipient : List.of(minorUser, memberGuardian.getId().toUserId(), extGuardian)) {
            NegativeBalanceNotification notification = (NegativeBalanceNotification) notificationsOf(recipient).get(0);
            assertThat(notification.addressee()).isEqualTo(minorUser);
            assertThat(notification.getAccountId()).isEqualTo(minor.getId());
            assertThat(notification.getNewBalance()).isEqualByComparingTo("-30");
        }
    }

    @Test
    @DisplayName("a further charge while the balance stays negative does not notify again")
    void notifiedOnlyOnCrossing() {
        charge(adult, "30");
        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(notificationsOf(adult.getId().toUserId())).hasSize(1));

        charge(adult, "20");
        charge(memberGuardian, "10");
        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(notificationsOf(memberGuardian.getId().toUserId())).hasSize(1));

        assertThat(notificationsOf(adult.getId().toUserId())).hasSize(1);
    }
}

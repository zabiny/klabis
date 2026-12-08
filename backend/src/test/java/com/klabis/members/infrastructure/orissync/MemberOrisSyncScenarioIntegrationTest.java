package com.klabis.members.infrastructure.orissync;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.OrisWebUrls;
import com.dpolach.api.orisclient.dto.ClubMember;
import com.dpolach.api.orisclient.dto.ClubMemberBuilder;
import com.klabis.CrossModuleTest;
import com.klabis.common.email.EmailMessage;
import com.klabis.common.email.EmailService;
import com.klabis.common.email.LoggingEmailService;
import com.klabis.common.settings.OrisClubKeyPort;
import com.klabis.common.users.UserService;
import com.klabis.common.users.domain.AccountStatus;
import com.klabis.members.MemberId;
import com.klabis.members.application.ManagementPort;
import com.klabis.sync.application.SynchronizationPort;
import com.klabis.sync.domain.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Wiring of the ORIS sync engine into the members module: discovery creates members. Field mapping
 * lives in {@link MemberProjectionMapperTest}.
 */
@CrossModuleTest(extraIncludes = "sync")
@ActiveProfiles({"test", "oris"})
@MockitoBean(types = {OrisApiClient.class, OrisWebUrls.class})
@DisplayName("Members on the sync engine")
class MemberOrisSyncScenarioIntegrationTest {

    @Autowired
    private OrisClubKeyPort orisClubKeyPort;

    @Autowired
    private MemberDiscoveryJob memberDiscoveryJob;

    @Autowired
    private SynchronizationPort synchronizationPort;

    @Autowired
    private ManagementPort managementPort;

    @Autowired
    private UserService userService;

    @Autowired
    private EmailService emailService;

    @Autowired
    private OrisApiClient orisApiClient;

    private static final AtomicInteger ORIS_ID_SEQUENCE = new AtomicInteger(733_000);

    @BeforeEach
    void setUp() {
        orisClubKeyPort.store("test-club-key");
    }

    @Test
    @DisplayName("discovery brings a new ORIS member in with the ORIS registration number and a PENDING_ACTIVATION user, sending no e-mail")
    void discoveryBringsNewMemberIn() {
        int orisId = nextOrisId();
        String regNum = regNumOf(orisId);
        Optional<EmailMessage> lastEmailBefore = loggingEmailService().getLastEmailSent();
        stubClubMembers(orisClubMember(orisId, regNum, "700000001"));

        memberDiscoveryJob.discoverNewMembers();

        SyncRecord record = enrolledRecord(orisId);
        assertThat(record.getStatus()).isEqualTo(SyncStatus.IN_SYNC);
        assertThat(managementPort.getMember(memberIdOf(record)).getRegistrationNumber().getValue())
                .isEqualTo(regNum);
        assertThat(userService.findUserByAnyUsername(regNum))
                .hasValueSatisfying(user -> assertThat(user.getAccountStatus()).isEqualTo(AccountStatus.PENDING_ACTIVATION));
        assertThat(loggingEmailService().getLastEmailSent()).isEqualTo(lastEmailBefore);
    }

    private static int nextOrisId() {
        return ORIS_ID_SEQUENCE.incrementAndGet();
    }

    private static String regNumOf(int orisId) {
        return "ZBM%04d".formatted(orisId % 10000);
    }

    private LoggingEmailService loggingEmailService() {
        assertThat(emailService).isInstanceOf(LoggingEmailService.class);
        return (LoggingEmailService) emailService;
    }

    private SyncRecord enrolledRecord(int orisId) {
        SyncedEntityReference reference = synchronizationPort.findByExternalReferences(
                        SyncEntityType.MEMBER, ExternalSystem.ORIS, List.of(String.valueOf(orisId)))
                .stream()
                .findFirst()
                .orElseThrow();
        return synchronizationPort.findByTarget(reference.target()).orElseThrow();
    }

    private static MemberId memberIdOf(SyncRecord record) {
        return new MemberId(UUID.fromString(record.getTarget().entityId()));
    }

    private static ClubMember orisClubMember(int id, String regNum, String phone) {
        return ClubMemberBuilder.builder()
                .id(id)
                .userId(1)
                .regNum(regNum)
                .memberFrom(LocalDate.of(2019, 8, 7))
                .memberTo(null)
                .valid(true)
                .username("user" + id)
                .firstName("Jan")
                .lastName("Novák")
                .email(regNum.toLowerCase() + "@example.com")
                .street("Testovací 1")
                .city("Brno")
                .zip("60000")
                .country("CZ")
                .birthday(LocalDate.of(1990, 1, 15))
                .phone(phone)
                .gender("M")
                .persNum("900115/0000")
                .nationality("CZ")
                .si("0")
                .build();
    }

    private void stubClubMembers(ClubMember... clubMembers) {
        Map<String, ClubMember> byId = new LinkedHashMap<>();
        for (ClubMember clubMember : clubMembers) {
            byId.put(String.valueOf(clubMember.id()), clubMember);
        }
        when(orisApiClient.getClubUserList("test-club-key"))
                .thenReturn(new OrisApiClient.OrisResponse<>(byId, "JSON", "OK", null, "getClubUserList"));
    }
}

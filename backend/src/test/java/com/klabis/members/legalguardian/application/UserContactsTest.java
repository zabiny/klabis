package com.klabis.members.legalguardian.application;

import com.klabis.common.users.UserId;
import com.klabis.members.MemberId;
import com.klabis.members.application.UserContact;
import com.klabis.members.application.UserContacts;
import com.klabis.members.domain.MemberRepository;
import com.klabis.members.legalguardian.domain.LegalGuardian;
import com.klabis.members.legalguardian.domain.LegalGuardianRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static com.klabis.members.MemberTestDataBuilder.aMemberWithId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

@DisplayName("UserContacts")
@ExtendWith(MockitoExtension.class)
class UserContactsTest {

    private static final UUID ADULT_UUID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID MINOR_UUID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UserId GUARDIAN_ID = new UserId(UUID.fromString("33333333-3333-3333-3333-333333333333"));
    private static final UserId STRANGER = new UserId(UUID.fromString("99999999-9999-9999-9999-999999999999"));

    @Mock
    private MemberRepository memberRepository;
    @Mock
    private LegalGuardianRepository legalGuardianRepository;

    private UserContacts userContacts;

    @BeforeEach
    void setUp() {
        userContacts = new MemberAndLegalGuardianUserContacts(memberRepository, legalGuardianRepository);
        lenient().when(memberRepository.findAllByIds(any())).thenAnswer(inv -> {
            Collection<MemberId> ids = inv.getArgument(0);
            return List.of(
                            aMemberWithId(ADULT_UUID).withName("Jan", "Novák").withEmail("jan@example.com")
                                    .withPhone("+420 777 000 111").withDateOfBirth(LocalDate.now().minusYears(40)).build(),
                            aMemberWithId(MINOR_UUID).withName("Kuba", "Novák")
                                    .withDateOfBirth(LocalDate.now().minusYears(10)).build())
                    .stream().filter(m -> ids.contains(m.getId())).toList();
        });
        lenient().when(legalGuardianRepository.findAllByIds(any())).thenAnswer(inv -> {
            Collection<UserId> ids = inv.getArgument(0);
            return List.of(LegalGuardian.create(new LegalGuardian.CreateLegalGuardian(GUARDIAN_ID, "Eva", "Svobodová",
                    "eva@example.com", "+420 601 000 000"))).stream().filter(g -> ids.contains(g.getId())).toList();
        });
    }

    @Test
    @DisplayName("resolves an adult member")
    void resolvesAdultMember() {
        assertThat(userContacts.resolve(List.of(new UserId(ADULT_UUID)))).singleElement().satisfies(contact -> {
            assertThat(contact.firstName()).isEqualTo("Jan");
            assertThat(contact.lastName()).isEqualTo("Novák");
            assertThat(contact.email()).isEqualTo("jan@example.com");
            assertThat(contact.phone()).isEqualTo("+420 777 000 111");
        });
    }

    @Test
    @DisplayName("resolves a minor member")
    void resolvesMinor() {
        assertThat(userContacts.resolve(List.of(new UserId(MINOR_UUID)))).singleElement().satisfies(contact -> {
            assertThat(contact.firstName()).isEqualTo("Kuba");
            assertThat(contact.userId()).isEqualTo(new UserId(MINOR_UUID));
        });
    }

    @Test
    @DisplayName("resolves a non-member legal guardian")
    void resolvesNonMemberGuardian() {
        assertThat(userContacts.resolve(List.of(GUARDIAN_ID))).singleElement().satisfies(contact -> {
            assertThat(contact.userId()).isEqualTo(GUARDIAN_ID);
            assertThat(contact.lastName()).isEqualTo("Svobodová");
            assertThat(contact.email()).isEqualTo("eva@example.com");
        });
    }

    @Test
    @DisplayName("omits unknown users")
    void omitsUnknownUsers() {
        assertThat(userContacts.resolve(List.of(STRANGER, GUARDIAN_ID))).extracting(UserContact::userId)
                .containsExactly(GUARDIAN_ID);
    }
}

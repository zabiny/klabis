package com.klabis.members.legalguardian.application;

import com.klabis.common.users.UserId;
import com.klabis.members.LegalGuardianContactDto;
import com.klabis.members.MemberId;
import com.klabis.members.legalguardiangroup.application.LegalGuardianGroupPort;
import com.klabis.members.legalguardian.domain.LegalGuardianRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("LegalGuardiansImpl.guardiansOf")
class LegalGuardiansImplTest {

    private static final MemberId MINOR = new MemberId(UUID.randomUUID());
    private static final UserId MEMBER_GUARDIAN = new UserId(UUID.randomUUID());
    private static final UserId EXTERNAL_GUARDIAN = new UserId(UUID.randomUUID());

    @Mock
    private LegalGuardianRepository legalGuardianRepository;
    @Mock
    private LegalGuardianGroupPort groupPort;
    @Mock
    private GuardianContactResolver contactResolver;

    private LegalGuardiansImpl legalGuardians() {
        return new LegalGuardiansImpl(legalGuardianRepository, groupPort, contactResolver);
    }

    @Test
    @DisplayName("returns user id, name and e-mail of member and non-member guardians")
    void returnsContactsOfAllGuardians() {
        when(groupPort.guardiansOf(MINOR)).thenReturn(Set.of(MEMBER_GUARDIAN, EXTERNAL_GUARDIAN));
        when(contactResolver.resolve(Set.of(MEMBER_GUARDIAN, EXTERNAL_GUARDIAN))).thenReturn(List.of(
                new GuardianContact(MEMBER_GUARDIAN, "Jan", "Novák", "jan@example.com", null, GuardianKind.MEMBER),
                new GuardianContact(EXTERNAL_GUARDIAN, "Eva", "Svobodová", "eva@example.com", "+420601000000",
                        GuardianKind.LEGAL_GUARDIAN)));

        assertThat(legalGuardians().guardiansOf(MINOR)).containsExactlyInAnyOrder(
                new LegalGuardianContactDto(MEMBER_GUARDIAN, "Jan", "Novák", "jan@example.com"),
                new LegalGuardianContactDto(EXTERNAL_GUARDIAN, "Eva", "Svobodová", "eva@example.com"));
    }

    @Test
    @DisplayName("returns nothing for a member without guardians")
    void emptyForAdult() {
        when(groupPort.guardiansOf(MINOR)).thenReturn(Set.of());

        assertThat(legalGuardians().guardiansOf(MINOR)).isEmpty();
        verifyNoInteractions(contactResolver);
    }

    @Test
    @DisplayName("wardsOf returns the minors of the groups the user guards")
    void wardsOfDelegatesToGroups() {
        when(groupPort.wardsOf(MEMBER_GUARDIAN)).thenReturn(Set.of(MINOR));

        assertThat(legalGuardians().wardsOf(MEMBER_GUARDIAN)).containsExactly(MINOR);
    }
}

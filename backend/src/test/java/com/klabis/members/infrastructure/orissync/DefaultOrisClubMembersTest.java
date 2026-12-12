package com.klabis.members.infrastructure.orissync;

import com.klabis.members.application.ClubKeyNotSetException;
import com.klabis.members.application.OrisClubMembers;
import com.klabis.members.application.OrisClubMembership;
import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.dto.ClubMember;
import com.dpolach.api.orisclient.dto.ClubMemberBuilder;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import com.klabis.common.settings.OrisClubKeyAccessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("DefaultOrisClubMembers")
class DefaultOrisClubMembersTest {

    @Mock
    private OrisApiClient orisApiClient;

    private final StubClubKeyAccessor clubKeyPort = new StubClubKeyAccessor();

    private OrisClubMembers orisClubMembers;

    @BeforeEach
    void setUp() {
        orisClubMembers = new DefaultOrisClubMembers(orisApiClient, clubKeyPort);
    }

    @Test
    @DisplayName("throws ClubKeyNotSetException and never calls OrisApiClient when no key is held")
    void throwsWhenNoKeyHeld() {
        assertThatThrownBy(() -> orisClubMembers.listClubMembers())
                .isInstanceOf(ClubKeyNotSetException.class);

        verify(orisApiClient, never()).getClubUserList(anyString());
    }

    @Test
    @DisplayName("lists memberships with ORIS id and validity, a missing validity counting as not valid")
    void listsMemberships() {
        clubKeyPort.store("key");
        Map<String, ClubMember> byId = new LinkedHashMap<>();
        byId.put("1", clubMember(1, true));
        byId.put("2", clubMember(2, false));
        byId.put("3", clubMember(3, null));
        doReturn(new OrisApiClient.OrisResponse<>(byId, "JSON", "OK", null, "getClubUserList"))
                .when(orisApiClient).getClubUserList("key");

        assertThat(orisClubMembers.listMemberships()).containsExactly(
                new OrisClubMembership("1", true),
                new OrisClubMembership("2", false),
                new OrisClubMembership("3", false));
    }

    private static ClubMember clubMember(int id, Boolean valid) {
        return ClubMemberBuilder.builder()
                .id(id)
                .regNum("ZBM000" + id)
                .valid(valid)
                .firstName("Jan")
                .lastName("Novak")
                .birthday(LocalDate.of(1990, 1, 15))
                .gender("M")
                .nationality("CZ")
                .persNum("900115/0000")
                .email("jan@example.com")
                .street("Testovaci 1")
                .city("Brno")
                .zip("60000")
                .country("CZ")
                .si("0")
                .build();
    }

    /**
     * Minimal in-memory accessor for this test: the shared adapter is package-private to
     * {@code common.settings}, and only its read side matters here.
     */
    private static final class StubClubKeyAccessor implements OrisClubKeyAccessor {

        private String key;

        @Override
        public boolean isSet() {
            return key != null;
        }

        @Override
        public String currentKey() {
            return key;
        }

        void store(String key) {
            this.key = key;
        }
    }
}

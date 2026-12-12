package com.klabis.members.infrastructure.orissync;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.dto.ClubMember;
import com.dpolach.api.orisclient.dto.ClubMemberBuilder;
import com.klabis.common.settings.OrisClubKeyAccessor;
import com.klabis.members.application.ClubKeyNotSetException;
import com.klabis.members.application.MemberNotFoundException;
import com.klabis.members.application.sync.MemberProjection;
import com.klabis.members.application.sync.OrisClubMembership;
import com.klabis.members.application.sync.OrisMemberSource;
import com.klabis.members.domain.Gender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
@DisplayName("OrisMemberSourceAdapter")
class OrisMemberSourceAdapterTest {

    private static final String ORIS_ID = "33630";

    @Mock
    private OrisApiClient orisApiClient;

    private final StubClubKeyAccessor clubKeyPort = new StubClubKeyAccessor();

    private OrisMemberSource source;

    @BeforeEach
    void setUp() {
        source = new OrisMemberSourceAdapter(orisApiClient, clubKeyPort);
    }

    @Test
    @DisplayName("throws ClubKeyNotSetException and never calls OrisApiClient when no key is held")
    void throwsWhenNoKeyHeld() {
        assertThatThrownBy(() -> source.listMemberships())
                .isInstanceOf(ClubKeyNotSetException.class);
        assertThatThrownBy(() -> source.read(ORIS_ID))
                .isInstanceOf(ClubKeyNotSetException.class);

        verify(orisApiClient, never()).getClubUserList(anyString());
    }

    @Test
    @DisplayName("lists memberships with ORIS id and validity, a missing validity counting as not valid")
    void listsMemberships() {
        clubKeyPort.key = "key";
        stubClubMembers(clubMember(1, true), clubMember(2, false), clubMember(3, null));

        assertThat(source.listMemberships()).containsExactly(
                new OrisClubMembership("1", true),
                new OrisClubMembership("2", false),
                new OrisClubMembership("3", false));
    }

    @Nested
    @DisplayName("read()")
    class ReadMethod {

        @Test
        @DisplayName("maps the matching ORIS club member entry into the canonical projection")
        void mapsMatchingEntryIntoProjection() {
            stubClubMembers(clubMember(33630, true));

            MemberProjection projection = source.read(ORIS_ID);

            assertThat(projection.firstName()).isEqualTo("Jan");
            assertThat(projection.lastName()).isEqualTo("Novák");
            assertThat(projection.registrationNumber()).isEqualTo("ZBM0001");
        }

        @Test
        @DisplayName("fails meaningfully when no ORIS club member matches the external id")
        void throwsWhenNoEntryMatches() {
            stubClubMembers(clubMember(99999, true));

            assertThatThrownBy(() -> source.read(ORIS_ID))
                    .isInstanceOf(MemberNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("read() field mapping")
    class ReadMapping {

        @Test
        @DisplayName("maps every ORIS-owned field into the projection")
        void mapsAllFields() {
            MemberProjection projection = read(UnaryOperator.identity());

            assertThat(projection).isEqualTo(new MemberProjection("ZBM0001", "Jan", "Novák",
                    LocalDate.of(1990, 1, 15), Gender.MALE, "CZ", "900115/0000", "jan@example.com", "+420700000001",
                    "Testovací 1", "Brno", "600 00", "CZ", "1000001"));
        }

        @ParameterizedTest(name = "gender \"{0}\" maps to {1}")
        @CsvSource(value = {"F,FEMALE", "X,null"}, nullValues = "null")
        @DisplayName("ORIS gender code maps to the Gender enum, unrecognised codes to null")
        void mapsGender(String orisGender, Gender expected) {
            assertThat(read(b -> b.gender(orisGender)).gender()).isEqualTo(expected);
        }

        @Test
        @DisplayName("si == 0 maps to no chip number, not \"0\"")
        void zeroSiMapsToNoChipNumber() {
            assertThat(read(b -> b.si("0")).chipNumber()).isNull();
        }

        @Test
        @DisplayName("blank optional text fields map to null")
        void blankFieldsMapToNull() {
            MemberProjection projection = read(b -> b.email("").street("  ").city(""));

            assertThat(projection.email()).isNull();
            assertThat(projection.street()).isNull();
            assertThat(projection.city()).isNull();
        }

        @Test
        @DisplayName("nationality is upper-cased defensively")
        void nationalityIsUpperCased() {
            assertThat(read(b -> b.nationality("cz")).nationality()).isEqualTo("CZ");
        }

        @Test
        @DisplayName("phone prefix comes from the postal country, not nationality, when they differ")
        void phonePrefixComesFromCountryNotNationality() {
            MemberProjection projection = read(b -> b.nationality("SK").country("CZ").phone("700000001"));

            assertThat(projection.nationality()).isEqualTo("SK");
            assertThat(projection.country()).isEqualTo("CZ");
            assertThat(projection.phone()).isEqualTo("+420700000001");
        }

        @ParameterizedTest(name = "{argumentSetName}")
        @MethodSource("invalidValuesDroppedAndLogged")
        @DisplayName("an invalid ORIS value is dropped, logging the ORIS id and field but not the value")
        void invalidValueIsDroppedAndLogged(UnaryOperator<ClubMemberBuilder> customizer,
                                            Function<MemberProjection, Object> droppedField,
                                            String loggedField,
                                            String rawValue,
                                            CapturedOutput output) {
            MemberProjection projection = read(customizer);

            assertThat(droppedField.apply(projection)).isNull();
            assertThat(output).contains("33630").contains(loggedField);
            assertThat(output).doesNotContain(rawValue);
        }

        static Stream<Arguments> invalidValuesDroppedAndLogged() {
            return Stream.of(
                    dropped("malformed birth number", b -> b.persNum("not-a-birth-number"),
                            MemberProjection::birthNumber, "birthNumber", "not-a-birth-number"),
                    dropped("birth number of a non-Czech national", b -> b.nationality("SK").persNum("900115/0000"),
                            MemberProjection::birthNumber, "birthNumber", "900115/0000"),
                    dropped("unparsable phone number", b -> b.phone("+420abc123"),
                            MemberProjection::phone, "phone", "+420abc123"),
                    dropped("malformed e-mail", b -> b.email("not-an-email"),
                            MemberProjection::email, "email", "not-an-email"),
                    dropped("unknown nationality", b -> b.nationality("QQ"),
                            MemberProjection::nationality, "nationality", "QQ"));
        }

        private static Arguments dropped(String label,
                                         UnaryOperator<ClubMemberBuilder> customizer,
                                         Function<MemberProjection, Object> droppedField,
                                         String loggedField,
                                         String rawValue) {
            return argumentSet(label, customizer, droppedField, loggedField, rawValue);
        }

        @Test
        @DisplayName("an unknown address country is dropped with the whole address, logging the ORIS id and field but not the value")
        void unknownAddressCountryDropsAddressAndLogs(CapturedOutput output) {
            MemberProjection projection = read(b -> b.country("QQ"));

            assertThat(projection.country()).isNull();
            assertThat(projection.street()).isNull();
            assertThat(projection.city()).isNull();
            assertThat(projection.postalCode()).isNull();
            assertThat(output).contains("33630").contains("country");
            assertThat(output).doesNotContain("QQ");
        }

        @Test
        @DisplayName("a partial address is dropped as a whole, including postal code and country, and logged with the ORIS id")
        void partialAddressIsClearedAsWhole(CapturedOutput output) {
            MemberProjection projection = read(b -> b.city(" "));

            assertThat(projection.street()).isNull();
            assertThat(projection.city()).isNull();
            assertThat(projection.postalCode()).isNull();
            assertThat(projection.country()).isNull();
            assertThat(output).contains("33630").contains("dropping address");
        }

        @Test
        @DisplayName("an address with only the country present is cleared, keeping nationality and phone prefix intact")
        void addressWithOnlyCountryIsCleared() {
            MemberProjection projection = read(b -> b.street(null).city(null).zip(null));

            assertThat(projection.street()).isNull();
            assertThat(projection.city()).isNull();
            assertThat(projection.postalCode()).isNull();
            assertThat(projection.country()).isNull();
            assertThat(projection.nationality()).isEqualTo("CZ");
            assertThat(projection.phone()).isEqualTo("+420700000001");
        }

        @Test
        @DisplayName("a fully absent address stays absent without any warning")
        void absentAddressIsNullWithoutWarning(CapturedOutput output) {
            MemberProjection projection = read(b -> b.street(null).city(null).zip(null).country(null).phone(null));

            assertThat(projection.street()).isNull();
            assertThat(projection.country()).isNull();
            assertThat(output).doesNotContain("dropping address");
        }

        @Test
        @DisplayName("a missing birth number is left null without any warning")
        void missingBirthNumberIsNullWithoutWarning(CapturedOutput output) {
            assertThat(read(b -> b.persNum(null)).birthNumber()).isNull();
            assertThat(output).doesNotContain("birthNumber");
        }
    }

    private MemberProjection read(UnaryOperator<ClubMemberBuilder> customizer) {
        stubClubMembers(referenceClubMember(customizer));
        return source.read(ORIS_ID);
    }

    private void stubClubMembers(ClubMember... clubMembers) {
        Map<String, ClubMember> byId = new LinkedHashMap<>();
        for (ClubMember clubMember : clubMembers) {
            byId.put(String.valueOf(clubMember.id()), clubMember);
        }
        clubKeyPort.key = "key";
        doReturn(new OrisApiClient.OrisResponse<>(byId, "JSON", "OK", null, "getClubUserList"))
                .when(orisApiClient).getClubUserList("key");
    }

    private static ClubMember clubMember(int id, Boolean valid) {
        return referenceClubMember(b -> b.id(id).valid(valid));
    }

    private static ClubMember referenceClubMember(UnaryOperator<ClubMemberBuilder> customizer) {
        ClubMemberBuilder builder = ClubMemberBuilder.builder()
                .id(33630)
                .userId(49207)
                .regNum("ZBM0001")
                .memberFrom(LocalDate.of(2019, 8, 7))
                .memberTo(null)
                .valid(true)
                .username("testuser1")
                .firstName("Jan")
                .lastName("Novák")
                .email("jan@example.com")
                .street("Testovací 1")
                .city("Brno")
                .zip("600 00")
                .country("CZ")
                .birthday(LocalDate.of(1990, 1, 15))
                .phone("700000001")
                .gender("M")
                .persNum("900115/0000")
                .nationality("CZ")
                .si("1000001");
        return customizer.apply(builder).build();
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
    }
}

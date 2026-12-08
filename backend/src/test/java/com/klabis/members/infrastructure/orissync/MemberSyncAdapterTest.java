package com.klabis.members.infrastructure.orissync;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.dto.ClubMember;
import com.dpolach.api.orisclient.dto.ClubMemberBuilder;
import com.klabis.common.settings.OrisClubKeyAccessor;
import com.klabis.members.MemberId;
import com.klabis.members.MemberTestDataBuilder;
import com.klabis.members.application.ManagementPort;
import com.klabis.members.application.MemberNotFoundException;
import com.klabis.members.application.RegistrationPort;
import com.klabis.members.domain.*;
import com.klabis.sync.domain.SyncProjection;
import com.klabis.sync.infrastructure.SyncProjectionCodec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
@DisplayName("MemberSyncAdapter")
class MemberSyncAdapterTest {

    @Mock
    private ManagementPort managementPort;

    @Mock
    private RegistrationPort registrationPort;

    @Mock
    private OrisApiClient orisApiClient;

    private final StubClubKeyAccessor clubKeyAccessor = new StubClubKeyAccessor();

    private MemberSyncAdapter adapter;

    private static final UUID MEMBER_UUID = UUID.randomUUID();
    private static final MemberId MEMBER_ID = new MemberId(MEMBER_UUID);
    private static final String ORIS_ID = "33630";

    @BeforeEach
    void setUp() {
        adapter = new MemberSyncAdapter(managementPort, registrationPort,
                new DefaultOrisClubMembers(orisApiClient, clubKeyAccessor));
    }

    @Test
    @DisplayName("declares pull-only-creating capabilities, containing sensitive data: no outward write, creates the local side")
    void declaresPullOnlyCreatingCapabilitiesWithSensitiveData() {
        var capabilities = adapter.capabilities();

        assertThat(capabilities.readsLocal()).isTrue();
        assertThat(capabilities.readsExternal()).isTrue();
        assertThat(capabilities.writesLocal()).isTrue();
        assertThat(capabilities.writesExternal()).isFalse();
        assertThat(capabilities.createsLocal()).isTrue();
        assertThat(capabilities.createsExternal()).isFalse();
        assertThat(capabilities.containsSensitiveData()).isTrue();
    }

    @Nested
    @DisplayName("createLocal()")
    class CreateLocalMethod {

        @Test
        @DisplayName("imports a member via RegistrationPort using the ORIS registration number and returns the new id")
        void importsMemberAndReturnsId() {
            MemberProjection projection = referenceProjection();
            Member imported = MemberTestDataBuilder.aMemberWithId(MEMBER_UUID).build();
            when(registrationPort.importMember(any(RegistrationPort.ImportMember.class))).thenReturn(imported);

            String entityId = adapter.createLocal(projection);

            ArgumentCaptor<RegistrationPort.ImportMember> captor =
                    ArgumentCaptor.forClass(RegistrationPort.ImportMember.class);
            Mockito.verify(registrationPort).importMember(captor.capture());

            RegistrationPort.ImportMember command = captor.getValue();
            assertThat(command.registrationNumber()).isEqualTo(new RegistrationNumber(projection.registrationNumber()));
            assertThat(command.details().personalInformation().getFirstName()).isEqualTo(projection.firstName());
            assertThat(command.details().personalInformation().getLastName()).isEqualTo(projection.lastName());
            assertThat(command.details().email().value()).isEqualTo(projection.email());
            assertThat(command.details().phone().value()).isEqualTo(projection.phone());
            assertThat(command.details().address().street()).isEqualTo(projection.street());
            assertThat(command.details().bankAccountNumber()).isNull();
            assertThat(command.details().registeredBy()).isNull();

            assertThat(entityId).isEqualTo(MEMBER_ID.value().toString());
        }

        @Test
        @DisplayName("imports a member whose ORIS record lacks address, e-mail, phone and birth number")
        void importsMemberWithoutOptionalContactData() {
            MemberProjection sparse = sparseProjection();
            when(registrationPort.importMember(any(RegistrationPort.ImportMember.class)))
                    .thenReturn(MemberTestDataBuilder.aMemberWithId(MEMBER_UUID).build());

            adapter.createLocal(sparse);

            ArgumentCaptor<RegistrationPort.ImportMember> captor =
                    ArgumentCaptor.forClass(RegistrationPort.ImportMember.class);
            Mockito.verify(registrationPort).importMember(captor.capture());
            RegistrationPort.RegisterNewMember details = captor.getValue().details();
            assertThat(details.address()).isNull();
            assertThat(details.email()).isNull();
            assertThat(details.phone()).isNull();
            assertThat(details.birthNumber()).isNull();
        }
    }

    @Nested
    @DisplayName("applyToLocal()")
    class ApplyToLocalMethod {

        @Test
        @DisplayName("builds a Member.SyncFromOris from the projection and calls ManagementPort.syncMemberFromOris")
        void buildsSyncFromOrisAndCallsManagementPort() {
            MemberProjection projection = referenceProjection();
            Member updated = MemberTestDataBuilder.aMemberWithId(MEMBER_UUID).build();
            when(managementPort.syncMemberFromOris(any(MemberId.class), any(Member.SyncFromOris.class)))
                    .thenReturn(updated);

            adapter.applyToLocal(MEMBER_UUID.toString(), projection);

            ArgumentCaptor<Member.SyncFromOris> captor = ArgumentCaptor.forClass(Member.SyncFromOris.class);
            Mockito.verify(managementPort).syncMemberFromOris(eq(MEMBER_ID), captor.capture());

            Member.SyncFromOris command = captor.getValue();
            assertThat(command.registrationNumber()).isEqualTo(new RegistrationNumber(projection.registrationNumber()));
            assertThat(command.firstName()).isEqualTo(projection.firstName());
            assertThat(command.lastName()).isEqualTo(projection.lastName());
            assertThat(command.email().value()).isEqualTo(projection.email());
            assertThat(command.phone().value()).isEqualTo(projection.phone());
            assertThat(command.address().street()).isEqualTo(projection.street());
            assertThat(command.chipNumber()).isEqualTo(projection.chipNumber());
        }

        @Test
        @DisplayName("passes absent address, e-mail, phone, birth number and chip number through as null, letting ORIS clear them")
        void passesAbsentOptionalDataThroughAsNull() {
            MemberProjection sparse = sparseProjection();
            when(managementPort.syncMemberFromOris(any(MemberId.class), any(Member.SyncFromOris.class)))
                    .thenReturn(MemberTestDataBuilder.aMemberWithId(MEMBER_UUID).build());

            adapter.applyToLocal(MEMBER_UUID.toString(), sparse);

            ArgumentCaptor<Member.SyncFromOris> captor = ArgumentCaptor.forClass(Member.SyncFromOris.class);
            Mockito.verify(managementPort).syncMemberFromOris(eq(MEMBER_ID), captor.capture());
            Member.SyncFromOris command = captor.getValue();
            assertThat(command.address()).isNull();
            assertThat(command.email()).isNull();
            assertThat(command.phone()).isNull();
            assertThat(command.birthNumber()).isNull();
            assertThat(command.chipNumber()).isNull();
        }
    }

    @Nested
    @DisplayName("readExternal()")
    class ReadExternalMethod {

        @Test
        @DisplayName("maps the matching ORIS club member entry into the canonical projection")
        void mapsMatchingEntryIntoProjection() {
            ClubMember clubMember = orisClubMember(ORIS_ID, "ZBM0001", "Jan", "Novák");
            stubClubMembers(clubMember);

            SyncProjection projection = adapter.readExternal(ORIS_ID);

            assertThat(projection).isInstanceOf(MemberProjection.class);
            assertThat(((MemberProjection) projection).firstName()).isEqualTo("Jan");
            assertThat(((MemberProjection) projection).lastName()).isEqualTo("Novák");
            assertThat(((MemberProjection) projection).registrationNumber()).isEqualTo("ZBM0001");
        }

        @Test
        @DisplayName("fails meaningfully when no ORIS club member matches the external id")
        void throwsWhenNoEntryMatches() {
            stubClubMembers(orisClubMember("99999", "ZBM0002", "Petr", "Svoboda"));

            assertThatThrownBy(() -> adapter.readExternal(ORIS_ID))
                    .isInstanceOf(MemberNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("readExternal() field mapping")
    class ReadExternalMapping {

        @Test
        @DisplayName("maps every ORIS-owned field into the projection")
        void mapsAllFields() {
            MemberProjection projection = readExternal(UnaryOperator.identity());

            assertThat(projection.registrationNumber()).isEqualTo("ZBM0001");
            assertThat(projection.firstName()).isEqualTo("Jan");
            assertThat(projection.lastName()).isEqualTo("Novák");
            assertThat(projection.dateOfBirth()).isEqualTo(LocalDate.of(1990, 1, 15));
            assertThat(projection.gender()).isEqualTo(Gender.MALE);
            assertThat(projection.nationality()).isEqualTo("CZ");
            assertThat(projection.birthNumber()).isEqualTo("900115/0000");
            assertThat(projection.email()).isEqualTo("jan@example.com");
            assertThat(projection.phone()).isEqualTo("+420700000001");
            assertThat(projection.street()).isEqualTo("Testovací 1");
            assertThat(projection.city()).isEqualTo("Brno");
            assertThat(projection.postalCode()).isEqualTo("600 00");
            assertThat(projection.country()).isEqualTo("CZ");
            assertThat(projection.chipNumber()).isEqualTo("1000001");
        }

        @ParameterizedTest(name = "gender \"{0}\" maps to {1}")
        @CsvSource(value = {"F,FEMALE", "X,null"}, nullValues = "null")
        @DisplayName("ORIS gender code maps to the Gender enum, unrecognised codes to null")
        void mapsGender(String orisGender, Gender expected) {
            assertThat(readExternal(b -> b.gender(orisGender)).gender()).isEqualTo(expected);
        }

        @Test
        @DisplayName("si == 0 maps to no chip number, not \"0\"")
        void zeroSiMapsToNoChipNumber() {
            assertThat(readExternal(b -> b.si("0")).chipNumber()).isNull();
        }

        @Test
        @DisplayName("blank optional text fields map to null")
        void blankFieldsMapToNull() {
            MemberProjection projection = readExternal(b -> b.email("").street("  ").city(""));

            assertThat(projection.email()).isNull();
            assertThat(projection.street()).isNull();
            assertThat(projection.city()).isNull();
        }

        @Test
        @DisplayName("nationality is upper-cased defensively")
        void nationalityIsUpperCased() {
            assertThat(readExternal(b -> b.nationality("cz")).nationality()).isEqualTo("CZ");
        }

        @Test
        @DisplayName("phone prefix comes from the postal country, not nationality, when they differ")
        void phonePrefixComesFromCountryNotNationality() {
            MemberProjection projection = readExternal(b -> b.nationality("SK").country("CZ").phone("700000001"));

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
            MemberProjection projection = readExternal(customizer);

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
            MemberProjection projection = readExternal(b -> b.country("QQ"));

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
            MemberProjection projection = readExternal(b -> b.city(" "));

            assertThat(projection.street()).isNull();
            assertThat(projection.city()).isNull();
            assertThat(projection.postalCode()).isNull();
            assertThat(projection.country()).isNull();
            assertThat(output).contains("33630").contains("dropping address");
        }

        @Test
        @DisplayName("an address with only the country present is cleared, keeping nationality and phone prefix intact")
        void addressWithOnlyCountryIsCleared() {
            MemberProjection projection = readExternal(b -> b.street(null).city(null).zip(null));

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
            MemberProjection projection = readExternal(b -> b.street(null).city(null).zip(null).country(null).phone(null));

            assertThat(projection.street()).isNull();
            assertThat(projection.country()).isNull();
            assertThat(output).doesNotContain("dropping address");
        }

        @Test
        @DisplayName("a missing birth number is left null without any warning")
        void missingBirthNumberIsNullWithoutWarning(CapturedOutput output) {
            assertThat(readExternal(b -> b.persNum(null)).birthNumber()).isNull();
            assertThat(output).doesNotContain("birthNumber");
        }
    }

    @Nested
    @DisplayName("readLocal()")
    class ReadLocalMethod {

        @Test
        @DisplayName("maps a local Member's ORIS-owned fields into the projection")
        void mapsMemberFields() {
            when(managementPort.getMember(MEMBER_ID)).thenReturn(referenceMember("1000001"));

            MemberProjection projection = (MemberProjection) adapter.readLocal(MEMBER_UUID.toString());

            assertThat(projection.registrationNumber()).isEqualTo("ZBM0001");
            assertThat(projection.firstName()).isEqualTo("Jan");
            assertThat(projection.lastName()).isEqualTo("Novák");
            assertThat(projection.dateOfBirth()).isEqualTo(LocalDate.of(1990, 1, 15));
            assertThat(projection.gender()).isEqualTo(Gender.MALE);
            assertThat(projection.nationality()).isEqualTo("CZ");
            assertThat(projection.birthNumber()).isEqualTo("900115/0000");
            assertThat(projection.email()).isEqualTo("jan@example.com");
            assertThat(projection.phone()).isEqualTo("+420700000001");
            assertThat(projection.street()).isEqualTo("Testovací 1");
            assertThat(projection.city()).isEqualTo("Brno");
            assertThat(projection.postalCode()).isEqualTo("600 00");
            assertThat(projection.country()).isEqualTo("CZ");
            assertThat(projection.chipNumber()).isEqualTo("1000001");
        }
    }

    @Nested
    @DisplayName("external and local views of equal data")
    class ViewsOfEqualData {

        @Test
        @DisplayName("hash equally, so equal data is not a phantom difference")
        void hashEqually() {
            when(managementPort.getMember(MEMBER_ID)).thenReturn(referenceMember("1000001"));

            assertThat(SyncProjectionCodec.hash(readExternal(UnaryOperator.identity())))
                    .isEqualTo(SyncProjectionCodec.hash(adapter.readLocal(MEMBER_UUID.toString())));
        }

        @Test
        @DisplayName("hash equally when there is no chip number (ORIS si=0, Klabis null)")
        void hashEquallyWithoutChipNumber() {
            when(managementPort.getMember(MEMBER_ID)).thenReturn(referenceMember(null));

            assertThat(SyncProjectionCodec.hash(readExternal(b -> b.si("0"))))
                    .isEqualTo(SyncProjectionCodec.hash(adapter.readLocal(MEMBER_UUID.toString())));
        }
    }

    private MemberProjection readExternal(UnaryOperator<ClubMemberBuilder> customizer) {
        stubClubMembers(referenceClubMember(customizer));
        return (MemberProjection) adapter.readExternal(ORIS_ID);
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

    private static Member referenceMember(String chipNumber) {
        Member member = Member.register(MemberRegisterMemberBuilder.builder()
                .id(MEMBER_ID)
                .registrationNumber(RegistrationNumber.of("ZBM0001"))
                .personalInformation(PersonalInformation.of(
                        "Jan", "Novák", LocalDate.of(1990, 1, 15), Nationality.of("CZ"), Gender.MALE))
                .address(Address.of("Testovací 1", "Brno", "600 00", Country.of("CZ")))
                .email(EmailAddress.of("jan@example.com"))
                .phone(PhoneNumber.of("+420700000001"))
                .birthNumber(BirthNumber.of("900115/0000"))
                .bankAccountNumber(null)
                .registeredBy(null)
                .build());
        member.syncFromOris(MemberSyncFromOrisBuilder.builder()
                .registrationNumber(member.getRegistrationNumber())
                .firstName(member.getFirstName())
                .lastName(member.getLastName())
                .dateOfBirth(member.getDateOfBirth())
                .gender(member.getGender())
                .nationality(member.getNationality())
                .birthNumber(member.getBirthNumber())
                .email(member.getEmail())
                .phone(member.getPhone())
                .address(member.getAddress())
                .chipNumber(chipNumber)
                .build());
        return member;
    }

    private static MemberProjection sparseProjection() {
        MemberProjection full = referenceProjection();
        return new MemberProjection(
                full.registrationNumber(), full.firstName(), full.lastName(), full.dateOfBirth(),
                full.gender(), full.nationality(), null, null, null, null, null, null, null, null);
    }

    private static MemberProjection referenceProjection() {
        return new MemberProjection(
                "ZBM0001",
                "Jan",
                "Novák",
                LocalDate.of(1990, 1, 15),
                Gender.MALE,
                "CZ",
                "9001151234",
                "jan@example.com",
                "+420123456789",
                "Testovací 1",
                "Brno",
                "60000",
                "CZ",
                "12345"
        );
    }

    private static ClubMember orisClubMember(String id, String regNum, String firstName, String lastName) {
        final int parsedId;
        try {
            parsedId = Integer.parseInt(id);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid club member id: " + id, e);
        }

        return ClubMemberBuilder.builder()
                .id(parsedId)
                .userId(1)
                .regNum(regNum)
                .memberFrom(LocalDate.of(2019, 8, 7))
                .memberTo(null)
                .valid(true)
                .username("user")
                .firstName(firstName)
                .lastName(lastName)
                .email("jan@example.com")
                .street("Testovací 1")
                .city("Brno")
                .zip("60000")
                .country("CZ")
                .birthday(LocalDate.of(1990, 1, 15))
                .phone("+420123456789")
                .gender("M")
                .persNum("9001151234")
                .nationality("CZ")
                .si("12345")
                .build();
    }

    private void stubClubMembers(ClubMember... clubMembers) {
        Map<String, ClubMember> byId = new java.util.LinkedHashMap<>();
        for (ClubMember clubMember : clubMembers) {
            byId.put(String.valueOf(clubMember.id()), clubMember);
        }
        clubKeyAccessor.key = "club-key";
        when(orisApiClient.getClubUserList("club-key"))
                .thenReturn(new OrisApiClient.OrisResponse<>(byId, "JSON", "OK", null, "getClubUserList"));
    }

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

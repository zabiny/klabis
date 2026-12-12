package com.klabis.members.application.sync;

import com.klabis.members.MemberId;
import com.klabis.members.MemberTestDataBuilder;
import com.klabis.members.application.ManagementPort;
import com.klabis.members.application.MemberNotFoundException;
import com.klabis.members.application.RegistrationPort;
import com.klabis.members.domain.*;
import com.klabis.sync.infrastructure.SyncProjectionCodec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("MemberSynchronization")
class MemberSynchronizationTest {

    @Mock
    private ManagementPort managementPort;

    @Mock
    private RegistrationPort registrationPort;

    @Mock
    private OrisMemberSource orisMemberSource;

    private MemberSynchronization adapter;

    private static final UUID MEMBER_UUID = UUID.randomUUID();
    private static final MemberId MEMBER_ID = new MemberId(MEMBER_UUID);
    private static final String ORIS_ID = "33630";

    @BeforeEach
    void setUp() {
        adapter = new MemberSynchronization(managementPort, registrationPort, orisMemberSource);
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
        @DisplayName("returns the projection the ORIS source reads for the external id")
        void returnsSourceProjection() {
            MemberProjection projection = referenceLocalProjection("1000001");
            when(orisMemberSource.read(ORIS_ID)).thenReturn(projection);

            assertThat(adapter.readExternal(ORIS_ID)).isSameAs(projection);
        }

        @Test
        @DisplayName("lets the source's not-found failure through")
        void propagatesNotFound() {
            when(orisMemberSource.read(ORIS_ID)).thenThrow(new MemberNotFoundException(ORIS_ID));

            assertThatThrownBy(() -> adapter.readExternal(ORIS_ID))
                    .isInstanceOf(MemberNotFoundException.class);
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
            when(orisMemberSource.read(ORIS_ID)).thenReturn(referenceLocalProjection("1000001"));

            assertThat(SyncProjectionCodec.hash(adapter.readExternal(ORIS_ID)))
                    .isEqualTo(SyncProjectionCodec.hash(adapter.readLocal(MEMBER_UUID.toString())));
        }

        @Test
        @DisplayName("hash equally when there is no chip number (ORIS si=0, Klabis null)")
        void hashEquallyWithoutChipNumber() {
            when(managementPort.getMember(MEMBER_ID)).thenReturn(referenceMember(null));
            when(orisMemberSource.read(ORIS_ID)).thenReturn(referenceLocalProjection(null));

            assertThat(SyncProjectionCodec.hash(adapter.readExternal(ORIS_ID)))
                    .isEqualTo(SyncProjectionCodec.hash(adapter.readLocal(MEMBER_UUID.toString())));
        }
    }

    /**
     * What the ORIS reader produces for its reference club member (see {@code OrisMemberSourceAdapterTest}).
     */
    private static MemberProjection referenceLocalProjection(String chipNumber) {
        return new MemberProjection("ZBM0001", "Jan", "Novák", LocalDate.of(1990, 1, 15), Gender.MALE, "CZ",
                "900115/0000", "jan@example.com", "+420700000001", "Testovací 1", "Brno", "600 00", "CZ", chipNumber);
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
}

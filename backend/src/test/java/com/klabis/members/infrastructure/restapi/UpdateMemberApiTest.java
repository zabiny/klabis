package com.klabis.members.infrastructure.restapi;

import com.klabis.common.concurrency.RecordedConflicts;
import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.members.MembersWebMvcTest;
import com.klabis.common.TargetGrant;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.domain.AuditMetadata;
import com.klabis.common.users.Authority;
import com.klabis.members.MemberId;
import com.klabis.members.MemberTestDataBuilder;
import com.klabis.members.application.ManagementPort;
import com.klabis.members.domain.*;
import com.klabis.sync.domain.SyncPairing;
import com.klabis.sync.application.SyncPairingLookup;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import com.klabis.common.users.UserId;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.List;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * API tests for PATCH /api/members/{id} endpoint.
 * <p>
 * Tests admin edit, member self-edit, authorization, and validation.
 * <p>
 * <b>Test Scope:</b> Controller unit tests focus on:
 * <ul>
 *   <li>HTTP status codes (204, 400, 403, 401)</li>
 *   <li>Service method invocation with expected command parameters (using Mockito.verify)</li>
 *   <li>Authorization checks for different user roles</li>
 * </ul>
 * <p>
 * The PATCH endpoint returns 204 No Content without response body.
 * To verify updated data, clients should call the GET endpoint after PATCH.
 * <p>
 * <b>What is NOT tested here:</b>
 * <ul>
 *   <li>Domain update logic - tested in domain unit tests</li>
 *   <li>Integration flows - tested in cross-module/E2E tests</li>
 * </ul>
 */
@DisplayName("Update Member Controller API Tests")
@MembersWebMvcTest
@ExtendWith(OutputCaptureExtension.class)
class UpdateMemberApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ManagementPort memberService;

    @Autowired
    private SyncPairingLookup pairingLookup;

    @BeforeEach
    void stubPairingNoneByDefault() {
        when(pairingLookup.pairingOf(any())).thenReturn(SyncPairing.NONE);
    }

    private final UUID testMemberId = UUID.randomUUID();

    private Member stubMember() {
        return stubMember(testMemberId);
    }

    private static Member stubMember(UUID id) {
        return MemberTestDataBuilder.aMember()
                .withId(id)
                .withAuditMetadata(new AuditMetadata(Instant.EPOCH, "test", Instant.EPOCH, "test", 3L))
                .withFirstName("Jan")
                .withLastName("Novak")
                .withRegistrationNumber("ZBM1234")
                .withDateOfBirth(LocalDate.of(1990, 1, 1))
                .withEmail("jan.novak@example.com")
                .withPhone("+420777123456")
                .withAddress(Address.of("Hlavní 1", "Praha", "11000", Country.of("CZ")))
                .withChipNumber("98765")
                .withIdentityCard(IdentityCard.of("OLD123", LocalDate.of(2090, 1, 1)))
                .withMedicalCourse(MedicalCourse.of(LocalDate.of(2020, 1, 1), Optional.of(LocalDate.of(2090, 1, 1))))
                .withTrainerLicense(TrainerLicense.of(TrainerLevel.T1, LocalDate.of(2090, 1, 1)))
                .withRefereeLicense(RefereeLicense.of(RefereeLevel.R1, LocalDate.of(2090, 1, 1)))
                .withDrivingLicenseGroup(com.klabis.members.domain.DrivingLicenseGroup.B)
                .withDietaryRestrictions("Gluten free")
                .withBirthNumber("900101/1234")
                .withBankAccountNumber("12345/6789")
                .build();
    }

    private static final String OWNER_ID = "00000000-0000-0000-0000-000000000001";
    private static final String ADMIN_ID = "729d897a-5676-431f-b22f-ad935af525ce";

    private List<Member.UpdateMember> givenBaseline() {
        return givenBaseline(testMemberId);
    }

    private List<Member.UpdateMember> givenBaseline(UUID id) {
        return StoredMember.givenStored(memberService, stubMember(id));
    }

    private ResultActions patchJson(UUID id, String json) throws Exception {
        return mockMvc.perform(patch("/api/members/{id}", id).header(HttpHeaders.IF_MATCH, "\"3\"")
                .contentType("application/json").content(json));
    }

    @Nested
    @DisplayName("PATCH /api/members/{id} with a form of another version than the stored one")
    class OutdatedMemberFormTests {

        @Autowired
        private ConcurrencyConflicts concurrencyConflicts;

        private RecordedConflicts recordedConflicts;

        @BeforeEach
        void recordConflicts() {
            recordedConflicts = new RecordedConflicts(concurrencyConflicts);
        }

        private ResultActions patchPhone(String phone, String ifMatch) throws Exception {
            var request = patch("/api/members/{id}", testMemberId)
                    .contentType("application/json")
                    .content("{\"phone\": \"" + phone + "\"}");
            if (ifMatch != null) {
                request.header(HttpHeaders.IF_MATCH, ifMatch);
            }
            return mockMvc.perform(request);
        }

        @Test
        @DisplayName("refuses an outdated form with 412 and saves nothing")
        @WithKlabisMockUser(userId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void refusesOutdatedForm(CapturedOutput output) throws Exception {
            var saved = givenBaseline();

            patchPhone("+420777000004", "\"2\"")
                    .andExpect(status().isPreconditionFailed())
                    .andExpect(jsonPath("$.type").value("/errors/concurrent-update"));

            assertThat(saved).isEmpty();

            assertThat(recordedConflicts.outdatedForms("member")).isEqualTo(1);
            assertThat(recordedConflicts.total()).isEqualTo(1);
            assertThat(RecordedConflicts.logLines(output)).singleElement().asString()
                    .contains("area=member, kind=outdated-form",
                            "id=" + testMemberId + ", formVersion=\"2\", currentVersion=\"3\"");
        }

        @Test
        @DisplayName("refuses an outdated form as outdated even when a value of it is invalid")
        @WithKlabisMockUser(userId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void outdatedFormWinsOverInvalidValue(CapturedOutput output) throws Exception {
            var saved = givenBaseline();

            patchPhone("123", "\"2\"").andExpect(status().isPreconditionFailed());
            patchPhone("123", "\"3\"").andExpect(status().isBadRequest());

            assertThat(saved).isEmpty();

            assertThat(recordedConflicts.outdatedForms("member")).isEqualTo(1);
            assertThat(recordedConflicts.total()).isEqualTo(1);
            assertThat(RecordedConflicts.logLines(output)).singleElement().asString()
                    .contains("area=member, kind=outdated-form",
                            "id=" + testMemberId + ", formVersion=\"2\", currentVersion=\"3\"");
        }

        @Test
        @DisplayName("refuses an edit without If-Match with 428 and saves nothing")
        @WithKlabisMockUser(userId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void refusesEditWithoutIfMatch(CapturedOutput output) throws Exception {
            var saved = givenBaseline();

            patchPhone("+420777000006", null)
                    .andExpect(status().isPreconditionRequired())
                    .andExpect(jsonPath("$.type").value("/errors/invalid-request"));

            assertThat(saved).isEmpty();

            assertThat(recordedConflicts.total()).isZero();
            assertThat(RecordedConflicts.logLines(output)).isEmpty();
        }
    }

    @Nested
    @DisplayName("PATCH /api/members/{id}")
    class UpdateMemberTests {

        @Test
        @DisplayName("administrator changes contact and reserved fields: 204, command is the baseline overlaid by the request and carries the editor")
        @WithKlabisMockUser(userId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void shouldUpdateContactAndReservedFieldsWhenAdmin() throws Exception {
            var saved = givenBaseline();

            patchJson(testMemberId, """
                    {"email": "new.email@example.com", "firstName": "Petr", "gender": "FEMALE",
                     "drivingLicenseGroup": "B",
                     "trainerLicense": {"level": "T2", "validityDate": "2099-01-01"}}
                    """)
                    .andExpect(status().isNoContent());

            assertThat(saved).hasSize(1);
            var command = saved.getFirst();
            assertThat(command.email()).isEqualTo(EmailAddress.of("new.email@example.com"));
            assertThat(command.firstName()).isEqualTo("Petr");
            assertThat(command.gender()).isEqualTo(com.klabis.members.domain.Gender.FEMALE);
            assertThat(command.drivingLicenseGroup()).isEqualTo(com.klabis.members.domain.DrivingLicenseGroup.B);
            assertThat(command.trainerLicense().level()).isEqualTo(TrainerLevel.T2);
            assertThat(command.phone()).isEqualTo(PhoneNumber.of("+420777123456"));
            assertThat(command.updatedBy()).isEqualTo(new UserId(UUID.fromString(ADMIN_ID)));
        }

        private static final String ALL_FIELDS = """
                {"email": "new@example.com", "phone": "+420999888777",
                 "address": {"street": "Nová 5", "city": "Brno", "postalCode": "60200", "country": "SK"},
                 "firstName": "Petr", "lastName": "Svoboda", "dateOfBirth": "1985-03-20", "gender": "FEMALE",
                 "chipNumber": "12345", "nationality": "SK",
                 "identityCard": {"cardNumber": "NEW987", "validityDate": "2099-01-01"},
                 "medicalCourse": {"completionDate": "2024-01-01", "validityDate": "2099-01-01"},
                 "trainerLicense": {"level": "T2", "validityDate": "2099-01-01"},
                 "refereeLicense": {"level": "R3", "validityDate": "2099-01-01"},
                 "drivingLicenseGroup": "A", "dietaryRestrictions": "Vegan",
                 "birthNumber": "850520/9876", "bankAccountNumber": "98765/4321"}
                """;

        private Member.UpdateMember patchAndCaptureCommand(String json) throws Exception {
            var saved = givenBaseline();
            patchJson(testMemberId, json).andExpect(status().isNoContent());
            assertThat(saved).hasSize(1);
            return saved.getFirst();
        }

        @Test
        @DisplayName("every request field is mapped onto the command")
        @WithKlabisMockUser(userId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void shouldMapAllFields() throws Exception {
            LocalDate validity = LocalDate.of(2099, 1, 1);

            var command = patchAndCaptureCommand(ALL_FIELDS);

            assertThat(command.email()).isEqualTo(EmailAddress.of("new@example.com"));
            assertThat(command.phone()).isEqualTo(PhoneNumber.of("+420999888777"));
            assertThat(command.address()).isEqualTo(Address.of("Nová 5", "Brno", "60200", Country.of("SK")));
            assertThat(command.firstName()).isEqualTo("Petr");
            assertThat(command.lastName()).isEqualTo("Svoboda");
            assertThat(command.dateOfBirth()).isEqualTo(LocalDate.of(1985, 3, 20));
            assertThat(command.gender()).isEqualTo(com.klabis.members.domain.Gender.FEMALE);
            assertThat(command.chipNumber()).isEqualTo("12345");
            assertThat(command.nationality()).isEqualTo(Nationality.of("SK"));
            assertThat(command.identityCard()).isEqualTo(IdentityCard.of("NEW987", validity));
            assertThat(command.medicalCourse())
                    .isEqualTo(MedicalCourse.of(LocalDate.of(2024, 1, 1), Optional.of(validity)));
            assertThat(command.trainerLicense()).isEqualTo(TrainerLicense.of(TrainerLevel.T2, validity));
            assertThat(command.refereeLicense()).isEqualTo(RefereeLicense.of(RefereeLevel.R3, validity));
            assertThat(command.drivingLicenseGroup()).isEqualTo(com.klabis.members.domain.DrivingLicenseGroup.A);
            assertThat(command.dietaryRestrictions()).isEqualTo("Vegan");
            assertThat(command.birthNumber()).isEqualTo(BirthNumber.of("850520/9876"));
            assertThat(command.bankAccountNumber()).isEqualTo(BankAccountNumber.of("98765/4321"));
            assertThat(command.updatedBy()).isEqualTo(new UserId(UUID.fromString(ADMIN_ID)));
        }

        @Test
        @DisplayName("fields absent from the request keep the baseline value")
        @WithKlabisMockUser(userId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void shouldKeepBaselineForAbsentFields() throws Exception {
            var command = patchAndCaptureCommand("{}");

            assertThat(command).isEqualTo(MemberUpdateMemberBuilder.builder(Member.UpdateMember.from(stubMember()))
                    .updatedBy(new UserId(UUID.fromString(ADMIN_ID))).build());
        }

        @Test
        @DisplayName("an explicit null clears the clearable fields")
        @WithKlabisMockUser(userId = ADMIN_ID, authorities = {Authority.MEMBERS_MANAGE})
        void shouldClearOnExplicitNull() throws Exception {
            var command = patchAndCaptureCommand("""
                    {"email": null, "phone": null, "address": null, "chipNumber": null, "identityCard": null,
                     "medicalCourse": null, "trainerLicense": null, "refereeLicense": null,
                     "drivingLicenseGroup": null, "dietaryRestrictions": null, "birthNumber": null,
                     "bankAccountNumber": null}
                    """);

            assertThat(command.email()).isNull();
            assertThat(command.phone()).isNull();
            assertThat(command.address()).isNull();
            assertThat(command.chipNumber()).isNull();
            assertThat(command.identityCard()).isNull();
            assertThat(command.medicalCourse()).isNull();
            assertThat(command.trainerLicense()).isNull();
            assertThat(command.refereeLicense()).isNull();
            assertThat(command.drivingLicenseGroup()).isNull();
            assertThat(command.dietaryRestrictions()).isNull();
            assertThat(command.birthNumber()).isNull();
            assertThat(command.bankAccountNumber()).isNull();
        }

        @Test
        @DisplayName("member updates own email: 204")
        @WithKlabisMockUser(memberId = OWNER_ID, authorities = {},
                targetGrants = @TargetGrant(authority = Authority.MEMBERS_EDIT_PROFILE, type = TargetType.MEMBER,
                        ids = OWNER_ID))
        void shouldAllowMemberToUpdateOwnEmail() throws Exception {
            UUID currentMemberId = UUID.fromString(OWNER_ID);
            var saved = givenBaseline(currentMemberId);

            patchJson(currentMemberId, "{\"email\": \"my.new.email@example.com\"}")
                    .andExpect(status().isNoContent());

            assertThat(saved).hasSize(1);
            assertThat(saved.getFirst().email()).isEqualTo(EmailAddress.of("my.new.email@example.com"));
        }

        /**
         * The owner is the only caller for whom field-level authorization decides anything: a
         * stranger is already refused by the endpoint's @HasAuthority, and an admin satisfies
         * every field.
         *
         * <p>gender is the field this guards because it reached production unenforced: an
         * allOf in the spec generated a bare Gender rather than a JsonNullable, and
         * RequestBodyFieldAuthorizationAdvice skips every component that is not
         * JsonNullable-typed.
         */
        @ParameterizedTest(name = "own {0} is refused with 403")
        @CsvSource({
                "firstName,Karel",
                "lastName,Changed",
                "dateOfBirth,1991-02-03",
                "gender,FEMALE",
                "nationality,SK",
                "birthNumber,900101/1234"
        })
        @WithKlabisMockUser(memberId = OWNER_ID, authorities = {},
                targetGrants = @TargetGrant(authority = Authority.MEMBERS_EDIT_PROFILE, type = TargetType.MEMBER,
                        ids = OWNER_ID))
        void shouldRejectMemberUpdatingOwnReservedField(String field, String value) throws Exception {
            givenBaseline(UUID.fromString(OWNER_ID));

            patchJson(UUID.fromString(OWNER_ID), "{\"%s\": \"%s\"}".formatted(field, value))
                    .andExpect(status().isForbidden());

            verify(memberService, never()).updateMember(any(), any());
        }

        static Stream<Arguments> unresolvableValues() {
            return Stream.of(
                    argumentSet("email", "{\"email\": \"invalid-email\"}", "invalid-email-address", "email"),
                    argumentSet("phone", "{\"phone\": \"123\"}", "invalid-phone-number", "phone"),
                    argumentSet("birthNumber", "{\"birthNumber\": \"12345\"}", "invalid-birth-number",
                            "birthNumber"),
                    argumentSet("bankAccountNumber", "{\"bankAccountNumber\": \"abc\"}",
                            "invalid-bank-account-number", "bankAccountNumber"),
                    argumentSet("nationality", "{\"nationality\": \"QQ\"}", "invalid-nationality", "nationality"),
                    argumentSet("address country", """
                            {"address": {"street": "Hlavní 1", "city": "Praha", "postalCode": "11000", "country": "QQ"}}
                            """, "invalid-address-country", "address.country"));
        }

        @ParameterizedTest
        @MethodSource("unresolvableValues")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_MANAGE})
        void shouldReturn400WithTypeAndFieldAndSaveNothingWhenValueInvalid(String body, String type, String field)
                throws Exception {
            var saved = givenBaseline();

            patchJson(testMemberId, body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.type").value("/errors/" + type))
                    .andExpect(jsonPath("$.field").value(field))
                    .andExpect(jsonPath("$.title").value("Bad Request"));

            assertThat(saved).isEmpty();
        }

        static Stream<Arguments> lengthAndFormatViolations() {
            return Stream.of(
                    violation("chipNumber with letters", "chipNumber", "{\"chipNumber\": \"ABC123\"}"),
                    violation("chipNumber over 50 characters", "chipNumber", "{\"chipNumber\": \"%s\"}".formatted("1".repeat(51))),
                    violation("dietaryRestrictions over 500 characters", "dietaryRestrictions",
                            "{\"dietaryRestrictions\": \"%s\"}".formatted("A".repeat(501))),
                    violation("firstName over 100 characters", "firstName", "{\"firstName\": \"%s\"}".formatted("A".repeat(101))),
                    violation("lastName over 100 characters", "lastName", "{\"lastName\": \"%s\"}".formatted("A".repeat(101))),
                    violation("email over 255 characters", "email",
                            "{\"email\": \"%s\"}".formatted("a".repeat(244) + "@example.com")),
                    violation("phone over 50 characters", "phone", "{\"phone\": \"%s\"}".formatted("+420" + "1".repeat(47))),
                    violation("nationality over 2 characters", "nationality", "{\"nationality\": \"CZEE\"}"),
                    violation("bankAccountNumber over 50 characters", "bankAccountNumber",
                            "{\"bankAccountNumber\": \"%s\"}".formatted("1".repeat(51))),
                    violation("identityCard number over 50 characters", "identityCard.cardNumber",
                            "{\"identityCard\": {\"cardNumber\": \"%s\", \"validityDate\": \"2030-01-01\"}}"
                                    .formatted("A".repeat(51))));
        }

        private static Arguments violation(String name, String field, String json) {
            return Arguments.of(Named.of(name, json), field);
        }

        @ParameterizedTest(name = "{0} should return 400 not 500")
        @MethodSource("lengthAndFormatViolations")
        @WithKlabisMockUser(authorities = {Authority.MEMBERS_MANAGE})
        void shouldReturn400WhenFieldViolatesLengthOrFormat(String json, String field) throws Exception {
            patchJson(testMemberId, json)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.title").value("Bad Request"))
                    .andExpect(jsonPath("$.fieldErrors['%s']".formatted(field)).exists());
        }
    }
}

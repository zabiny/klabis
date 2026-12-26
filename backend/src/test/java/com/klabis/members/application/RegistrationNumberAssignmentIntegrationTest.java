package com.klabis.members.application;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.TestApplicationConfiguration;
import com.klabis.members.domain.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@KlabisModuleTest(extraIncludes = "sync")
@CleanupTestData
@Import(TestApplicationConfiguration.class)
@DisplayName("Registration number assignment integration test")
class RegistrationNumberAssignmentIntegrationTest {

    @Autowired
    private RegistrationPort registrationPort;
    @Autowired
    private MemberRepository memberRepository;

    private RegistrationPort.RegisterNewMember adultBornIn1995(Gender gender, String email) {
        return new RegistrationPort.RegisterNewMember(
                PersonalInformation.of("Alex", "Novotný", LocalDate.of(1995, 4, 10), Nationality.of("SK"), gender),
                Address.of("Hlavní 1", "Brno", "60200", Country.of("CZ")),
                EmailAddress.of(email), PhoneNumber.of("+420777111222"), null, null, null);
    }

    @Test
    @DisplayName("a number adopted from ORIS does not block the next registration")
    void adoptedNumberDoesNotBlockRegistration() {
        registrationPort.importMember(new RegistrationPort.ImportMember(
                adultBornIn1995(Gender.MALE, "imported@example.com"), RegistrationNumber.of("ZBM9501")));

        Member member = registrationPort.registerMember(adultBornIn1995(Gender.MALE, "registered@example.com"));

        assertThat(member.getRegistrationNumber()).isEqualTo(RegistrationNumber.of("ZBM9502"));
    }

    @Test
    @DisplayName("a woman with a number from the men's sequence keeps it and the next woman gets the first women's number")
    void womanWithNumberFromMensSequenceKeepsIt() {
        Member first = registrationPort.importMember(new RegistrationPort.ImportMember(
                adultBornIn1995(Gender.FEMALE, "first@example.com"), RegistrationNumber.of("ZBM9500")));

        Member second = registrationPort.registerMember(adultBornIn1995(Gender.FEMALE, "second@example.com"));

        assertThat(second.getRegistrationNumber()).isEqualTo(RegistrationNumber.of("ZBM9550"));
        assertThat(memberRepository.findById(first.getId()).orElseThrow().getRegistrationNumber())
                .isEqualTo(RegistrationNumber.of("ZBM9500"));
    }
}

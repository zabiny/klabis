package com.klabis.members.domain;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Domain service for generating unique registration numbers in format XXXYYDD (club code, two-digit
 * birth year, number from the {@link RegistrationNumberSequence}).
 */
public class RegistrationNumberGenerator {

    private final String clubCode;
    private final MemberRepository memberRepository;

    /**
     * @param clubCode         club code (exactly 3 characters)
     * @param memberRepository repository for querying existing members
     * @throws IllegalArgumentException if club code is invalid
     */
    public RegistrationNumberGenerator(String clubCode, MemberRepository memberRepository) {
        if (clubCode == null || clubCode.isBlank()) {
            throw new IllegalArgumentException("Club code is required");
        }
        if (clubCode.length() != 3) {
            throw new IllegalArgumentException("Club code must be exactly 3 characters");
        }

        this.clubCode = clubCode.toUpperCase();
        this.memberRepository = Objects.requireNonNull(memberRepository, "Member repository is required");
    }

    /**
     * Generates a new registration number for a member.
     *
     * @param dateOfBirth member's date of birth
     * @param gender      member's gender
     * @return generated registration number
     * @throws IllegalArgumentException          if dateOfBirth or gender is null
     * @throws NoFreeRegistrationNumberException if the sequence is full
     */
    public RegistrationNumber generate(LocalDate dateOfBirth, Gender gender) {
        if (dateOfBirth == null) {
            throw new IllegalArgumentException("Date of birth is required for registration number generation");
        }
        if (gender == null) {
            throw new IllegalArgumentException("Gender is required for registration number generation");
        }

        RegistrationNumberSequence sequence = RegistrationNumberSequence.of(clubCode, dateOfBirth, gender);

        return sequence.next(memberRepository.findRegistrationNumbersInUse(clubCode, sequence.twoDigitBirthYear()));
    }
}

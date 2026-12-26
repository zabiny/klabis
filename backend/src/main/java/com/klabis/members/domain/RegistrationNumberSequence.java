package com.klabis.members.domain;

import org.jmolecules.ddd.annotation.ValueObject;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The numbers available for one gender within one two-digit birth year of the club. Birth years a
 * hundred years apart therefore share a sequence.
 */
@ValueObject
public record RegistrationNumberSequence(String clubCode, int twoDigitBirthYear, Gender gender) {

    private static final int SIZE = 50;

    public static RegistrationNumberSequence of(String clubCode, LocalDate dateOfBirth, Gender gender) {
        return new RegistrationNumberSequence(clubCode, dateOfBirth.getYear() % 100, gender);
    }

    /**
     * The number following the highest one comes before any gap, because a gap may belong to a former
     * member this application does not know.
     *
     * @throws IllegalStateException if every number of the sequence is in use
     */
    public RegistrationNumber next(Collection<RegistrationNumber> numbersInUse) {
        String prefix = "%s%02d".formatted(clubCode, twoDigitBirthYear);
        int first = gender == Gender.MALE ? 0 : SIZE;
        int last = first + SIZE - 1;

        Set<Integer> used = numbersInUse.stream()
                .map(RegistrationNumber::getValue)
                .filter(value -> value.startsWith(prefix))
                .map(value -> Integer.parseInt(value.substring(prefix.length())))
                .filter(number -> number >= first && number <= last)
                .collect(Collectors.toSet());

        int highest = used.stream().mapToInt(Integer::intValue).max().orElse(first - 1);
        int next = highest < last
                ? highest + 1
                : IntStream.rangeClosed(first, last)
                .filter(number -> !used.contains(number))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Cannot generate registration number: no free number in sequence %s %02d-%02d"
                                .formatted(prefix, first, last)));

        return new RegistrationNumber("%s%02d".formatted(prefix, next));
    }
}

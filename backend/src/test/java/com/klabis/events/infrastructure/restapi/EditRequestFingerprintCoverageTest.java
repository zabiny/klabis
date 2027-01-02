package com.klabis.events.infrastructure.restapi;

import com.klabis.events.domain.Event;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

@DisplayName("Fingerprint of the edit forms")
class EditRequestFingerprintCoverageTest {

    // Which component of the command, whose fingerprint is taken, stores each field of the request
    static Stream<Arguments> editRequests() {
        return Stream.of(
                argumentSet("event", UpdateEventRequest.class, Event.UpdateEvent.class, Map.ofEntries(
                        entry("name", "name"),
                        entry("eventDate", "eventDate"),
                        entry("location", "location"),
                        entry("organizer", "organizer"),
                        entry("websiteUrl", "websiteUrl"),
                        entry("memberInfo", "memberInfo"),
                        entry("coordinators", "coordinators"),
                        entry("eventTypeId", "eventTypeId"),
                        entry("deadlines", "registrationDeadlines"),
                        entry("categories", "categoryChanges"),
                        entry("ranking", "ranking"),
                        entry("baseEntryFee", "baseEntryFee"),
                        entry("transportMode", "transportOffer"),
                        entry("busCapacity", "transportOffer"),
                        entry("busSubstitutes", "transportOffer"),
                        entry("sharedAccommodationEnabled", "sharedAccommodationEnabled"),
                        entry("accommodationCapacity", "accommodationCapacity"),
                        entry("accommodationSubstitutes", "accommodationCapacity"),
                        entry("siUsage", "siPolicy"),
                        entry("siRentalAllowed", "siPolicy"))),
                argumentSet("registration", EditRegistrationRequest.class, Event.EditRegistrationCommand.class,
                        Map.ofEntries(
                                entry("siCardNumber", "siCardNumber"),
                                entry("wantsToRentSi", "wantsToRentSi"),
                                entry("categoryId", "categoryId"),
                                entry("transportChoice", "transport"),
                                entry("offeredCarSeats", "transport"),
                                entry("accommodationChoice", "wantsSharedAccommodation"),
                                entry("internalNote", "internalNote"),
                                entry("orisNote", "orisNote"))));
    }

    @ParameterizedTest
    @MethodSource("editRequests")
    @DisplayName("covers every field of the edit request, otherwise an outdated form could overwrite it")
    void coversEveryFieldOfTheRequest(Class<? extends Record> request, Class<? extends Record> command,
                                      Map<String, String> componentOfField) {
        assertThat(componentOfField.keySet()).containsExactlyInAnyOrderElementsOf(namesOf(request));
        assertThat(namesOf(command)).containsAll(componentOfField.values());
    }

    private static List<String> namesOf(Class<? extends Record> record) {
        return Arrays.stream(record.getRecordComponents()).map(RecordComponent::getName).toList();
    }
}

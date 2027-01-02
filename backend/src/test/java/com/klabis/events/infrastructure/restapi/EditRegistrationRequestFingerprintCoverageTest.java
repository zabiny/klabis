package com.klabis.events.infrastructure.restapi;

import com.klabis.events.domain.Event;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Fingerprint of the registration edit form")
class EditRegistrationRequestFingerprintCoverageTest {

    // Which component of the command, whose fingerprint is taken, stores each field of the request
    private static final Map<String, String> COMPONENT_OF_FIELD = Map.of(
            "siCardNumber", "siCardNumber",
            "wantsToRentSi", "wantsToRentSi",
            "categoryId", "categoryId",
            "transportChoice", "transport",
            "offeredCarSeats", "transport",
            "accommodationChoice", "wantsSharedAccommodation",
            "internalNote", "internalNote",
            "orisNote", "orisNote");

    @Test
    @DisplayName("covers every field of the edit request, otherwise an outdated form could overwrite it")
    void coversEveryFieldOfTheRequest() {
        assertThat(COMPONENT_OF_FIELD.keySet())
                .containsExactlyInAnyOrderElementsOf(namesOf(EditRegistrationRequest.class));
        assertThat(namesOf(Event.EditRegistrationCommand.class)).containsAll(COMPONENT_OF_FIELD.values());
    }

    private static List<String> namesOf(Class<? extends Record> record) {
        return Arrays.stream(record.getRecordComponents()).map(RecordComponent::getName).toList();
    }
}

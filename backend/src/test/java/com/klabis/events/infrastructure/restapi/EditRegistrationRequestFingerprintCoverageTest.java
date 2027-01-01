package com.klabis.events.infrastructure.restapi;

import com.klabis.events.domain.RegistrationFormValues;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Fingerprint of the registration edit form")
class EditRegistrationRequestFingerprintCoverageTest {

    @Test
    @DisplayName("covers every field of the edit request, otherwise an outdated form could overwrite it")
    void coversEveryFieldOfTheRequest() {
        assertThat(namesOf(RegistrationFormValues.class))
                .containsExactlyInAnyOrder(namesOf(EditRegistrationRequest.class));
    }

    private static String[] namesOf(Class<? extends Record> record) {
        return Arrays.stream(record.getRecordComponents()).map(RecordComponent::getName).toArray(String[]::new);
    }
}

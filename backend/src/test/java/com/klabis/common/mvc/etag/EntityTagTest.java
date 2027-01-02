package com.klabis.common.mvc.etag;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("EntityTag")
class EntityTagTest {

    @Test
    @DisplayName("writes the state in quotes")
    void quotesTheState() {
        assertThat(EntityTag.of(3L).headerValue()).isEqualTo("\"3\"");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"3\"", "W/\"3\""})
    @DisplayName("accepts the strong and the weak form of the current state")
    void acceptsStrongAndWeak(String ifMatch) {
        assertThat(EntityTag.required(ifMatch)).isEqualTo(EntityTag.of(3));
    }

    @ParameterizedTest
    @ValueSource(strings = {"3", "*", "\"2\", \"3\"", "w/\"3\"", "\"", "", "W/"})
    @DisplayName("matches nothing with any other value")
    void matchesNothingElse(String ifMatch) {
        assertThat(EntityTag.required(ifMatch)).isNotEqualTo(EntityTag.of(3));
    }

    @Test
    @DisplayName("refuses a missing header")
    void refusesMissingHeader() {
        assertThatThrownBy(() -> EntityTag.required(null)).isInstanceOf(MissingIfMatchException.class);
    }
}

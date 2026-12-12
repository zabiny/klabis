package com.klabis.common.timetravel.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TimeOffsetTest {

    @Test
    void startsAtZeroDays() {
        assertThat(TimeOffset.none().days()).isZero();
    }

    @Test
    void advancedByOneDayAddsOneDay() {
        assertThat(new TimeOffset(4).advancedByOneDay().days()).isEqualTo(5);
    }

    @Test
    void negativeOffsetCannotBeCreated() {
        assertThatThrownBy(() -> new TimeOffset(-1)).isInstanceOf(IllegalArgumentException.class);
    }
}

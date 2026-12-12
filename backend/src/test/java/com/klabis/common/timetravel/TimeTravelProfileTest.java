package com.klabis.common.timetravel;

import com.klabis.common.ApplicationClock;
import com.klabis.common.timetravel.application.TimeTravel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class TimeTravelProfileTest {

    @Autowired
    ApplicationContext context;

    @AfterEach
    void resetClock() {
        ApplicationClock.reset();
    }

    @Test
    void withoutProfileNoTimeTravelBeanExistsAndClockIsSystemClock() {
        assertThat(context.getBeanNamesForType(TimeTravel.class)).isEmpty();
        assertThat(ApplicationClock.today()).isEqualTo(LocalDate.now());
    }
}

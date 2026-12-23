package com.klabis.common.scheduling.application;

import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Job engines plan in real time, so job runs are stamped with real time too and do not follow the application time.
 */
@Component
class SchedulingClock {

    Instant now() {
        return Instant.now();
    }
}

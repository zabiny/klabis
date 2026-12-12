package com.klabis.common.timetravel.application;

import com.klabis.common.timetravel.domain.TimeOffset;

import java.time.Instant;

public record TimeTravelState(Instant applicationTime, TimeOffset offset) {
}

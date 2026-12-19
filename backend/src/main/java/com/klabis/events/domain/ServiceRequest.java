package com.klabis.events.domain;

import java.time.Instant;

/**
 * A registration's request for a shared service, with the time it was made.
 */
public interface ServiceRequest {

    Instant requestedAt();
}

package com.klabis.events.domain;

/**
 * Position of one request in the order of requests against a {@link Capacity}. Shared by every service
 * (transport, accommodation); the frontend words it per service.
 */
public enum AllocationStatus {
    PLACE,
    SUBSTITUTE,
    NONE
}

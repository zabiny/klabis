package com.klabis.events.application;

import com.klabis.common.exceptions.AuthorizationException;
import com.klabis.common.exceptions.UserFacingError;

import java.util.Set;

public class AccommodationListAccessDeniedException extends AuthorizationException implements UserFacingError {

    private static final String CALLER_NOT_PERMITTED = "accommodation-list-access-denied";
    private static final String SHARED_ACCOMMODATION_NOT_OFFERED = "shared-accommodation-not-offered";

    private final String errorType;

    private AccommodationListAccessDeniedException(String message, String errorType) {
        super(message);
        this.errorType = errorType;
    }

    public static AccommodationListAccessDeniedException callerNotPermitted() {
        return new AccommodationListAccessDeniedException(
                "Access to accommodation list requires EVENTS:REGISTER_MEMBER authority or being the event coordinator",
                CALLER_NOT_PERMITTED);
    }

    public static AccommodationListAccessDeniedException sharedAccommodationNotOffered() {
        return new AccommodationListAccessDeniedException(
                "Accommodation list is available only when the event offers shared accommodation",
                SHARED_ACCOMMODATION_NOT_OFFERED);
    }

    @Override
    public String errorType() {
        return errorType;
    }

    @Override
    public Set<String> errorTypes() {
        return Set.of(CALLER_NOT_PERMITTED, SHARED_ACCOMMODATION_NOT_OFFERED);
    }
}

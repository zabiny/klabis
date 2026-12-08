package com.klabis.events.application;

import com.klabis.common.exceptions.ConflictException;
import com.klabis.common.exceptions.UserFacingError;
import com.klabis.events.EventId;

public class EventTagsNotAllowedException extends ConflictException implements UserFacingError {

    public EventTagsNotAllowedException(EventId eventId) {
        super("Tags can be changed only on ACTIVE events: " + eventId);
    }
}

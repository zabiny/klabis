package com.klabis.common.mvc.etag;

import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.common.concurrency.OutdatedFormArea;

public final class OutdatedForms {

    private OutdatedForms() {
    }

    /**
     * Refuses an edit based on data which changed after the form was opened. Call it from the change function passed
     * to the application service, so that the state compared is the one which gets saved.
     *
     * @throws OutdatedFormException after recording the conflict
     */
    public static void requireCurrent(ConcurrencyConflicts conflicts, OutdatedFormArea area, Object id,
                                      EntityTag openedWith, EntityTag current) {
        if (!openedWith.equals(current)) {
            conflicts.outdatedForm(area, id, openedWith.headerValue(), current.headerValue());
            throw new OutdatedFormException();
        }
    }
}

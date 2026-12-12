package com.klabis.events;

import com.klabis.events.application.EventDetail;
import com.klabis.events.application.EventManagementPort;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;

public final class EventDetailStubs {

    private EventDetailStubs() {
    }

    /**
     * Makes {@code getEventDetail} return the event stubbed on {@code getEvent}, without a summary.
     */
    public static void delegateToGetEvent(EventManagementPort port) {
        doAnswer(invocation -> new EventDetail(port.getEvent(invocation.getArgument(0), invocation.getArgument(1)), null))
                .when(port).getEventDetail(any(), anyBoolean());
    }
}

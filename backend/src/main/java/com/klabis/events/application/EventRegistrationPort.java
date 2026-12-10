package com.klabis.events.application;

import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.List;

@PrimaryPort
public interface EventRegistrationPort {

    void registerMember(@NonNull EventId eventId, @NonNull MemberId memberId, Event.RegisterCommand command,
                        @NonNull UserId actor);

    void unregisterMember(@NonNull EventId eventId, @NonNull MemberId memberId, @Nullable String reason,
                          @NonNull UserId actor);

    void editRegistration(@NonNull EventId eventId, @NonNull MemberId memberId, Event.EditRegistrationCommand command);

    void excuseRegistration(@NonNull EventId eventId, @NonNull MemberId memberId, @NonNull ExcuseReason reason);

    void withdrawExcuse(@NonNull EventId eventId, @NonNull MemberId memberId);

    void markPresence(@NonNull EventId eventId, @NonNull MemberId memberId, boolean present);

    List<EventRegistration> listRegistrations(@NonNull EventId eventId);

}

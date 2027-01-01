package com.klabis.events.application;

import com.klabis.common.concurrency.EntityTag;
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

    /**
     * @param openedWith fingerprint of the registration values the edit form was opened with; {@code null} when the
     *                   caller has no form of one registration, then the values are saved without comparing
     * @throws com.klabis.common.concurrency.OutdatedFormException when the values changed meanwhile; nothing is saved
     */
    void editRegistration(@NonNull EventId eventId, @NonNull MemberId memberId, Event.EditRegistrationCommand command,
                          @NonNull UserId actor, @Nullable EntityTag openedWith);

    void excuseRegistration(@NonNull EventId eventId, @NonNull MemberId memberId, @NonNull ExcuseReason reason);

    void withdrawExcuse(@NonNull EventId eventId, @NonNull MemberId memberId);

    void markPresence(@NonNull EventId eventId, @NonNull MemberId memberId, boolean present);

    List<EventRegistration> listRegistrations(@NonNull EventId eventId);

    /**
     * Registrations of a non-draft event sorted by {@code sort} ({@code field[,desc]}). Sorting by
     * {@code registrationTime} needs registrations-overview access to the event; without it, and for a missing or
     * unknown field, the order is registration time ascending.
     */
    RegistrationList listRegistrations(@NonNull EventId eventId, @Nullable String sort);

    /**
     * Defaults to prefill a new registration of the member (name and SI card from the member profile).
     *
     * @throws org.springframework.security.access.AccessDeniedException without EVENTS:REGISTER_MEMBER over the member
     */
    RegistrationDefaults registrationDefaults(@NonNull EventId eventId, @NonNull MemberId memberId);

    /**
     * @throws com.klabis.events.domain.RegistrationNotFoundException if the member is not registered
     */
    RegistrationDetail getRegistration(@NonNull EventId eventId, @NonNull MemberId memberId);

}

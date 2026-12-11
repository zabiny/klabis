package com.klabis.events.application;

import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.events.domain.AllowedRegistrationWindow;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
public class EventRegistrationService implements EventRegistrationPort {

    private final EventRepository eventRepository;
    private final RegistrationEligibility eligibility;
    private final UnregisterReasonPolicy unregisterReasonPolicy;
    private final Clock clock;

    EventRegistrationService(EventRepository eventRepository, RegistrationEligibility eligibility,
                             UnregisterReasonPolicy unregisterReasonPolicy, Clock clock) {
        this.eventRepository = eventRepository;
        this.eligibility = eligibility;
        this.unregisterReasonPolicy = unregisterReasonPolicy;
        this.clock = clock;
    }

    @Override
    public void registerMember(@NonNull EventId eventId, @NonNull MemberId memberId, Event.RegisterCommand command,
                               @NonNull UserId actor) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        AllowedRegistrationWindow window = eligibility.windowFor(event);
        if (eligibility.of(event, memberId, window).refusalOf(RegistrationAction.REGISTER).filter(Refusal.MEMBER_BLOCKED::equals).isPresent()) {
            throw new MemberRegistrationBlockedException(memberId);
        }

        event.registerMember(memberId, command, window, actor);
        eventRepository.save(event);
    }

    @Override
    public void unregisterMember(@NonNull EventId eventId, @NonNull MemberId memberId, @Nullable String reason,
                                 @NonNull UserId actor) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));
        AllowedRegistrationWindow window = eligibility.windowFor(event);
        String trimmedReason = StringUtils.hasText(reason) ? reason.trim() : null;

        boolean unregisterPossible = eligibility.of(event, memberId, window).allows(RegistrationAction.UNREGISTER);
        if (unregisterPossible && trimmedReason == null && unregisterReasonPolicy.isRequired(actor, memberId)) {
            throw new UnregisterReasonRequiredException();
        }

        event.unregisterMember(new Event.UnregisterMember(memberId, actor, trimmedReason), window);
        eventRepository.save(event);
    }

    @Override
    public void editRegistration(@NonNull EventId eventId, @NonNull MemberId memberId, Event.EditRegistrationCommand command) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));
        event.editRegistration(memberId, command, eligibility.windowFor(event));
        eventRepository.save(event);
    }

    @Override
    public void excuseRegistration(@NonNull EventId eventId, @NonNull MemberId memberId, @NonNull ExcuseReason reason) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));
        event.excuseRegistration(memberId, reason, LocalDate.now(clock));
        eventRepository.save(event);
    }

    @Override
    public void withdrawExcuse(@NonNull EventId eventId, @NonNull MemberId memberId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));
        event.withdrawExcuse(memberId, LocalDate.now(clock));
        eventRepository.save(event);
    }

    @Override
    public void markPresence(@NonNull EventId eventId, @NonNull MemberId memberId, boolean present) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));
        event.markPresence(memberId, present, LocalDate.now(clock));
        eventRepository.save(event);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EventRegistration> listRegistrations(@NonNull EventId eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        return event.getRegistrations();
    }

}

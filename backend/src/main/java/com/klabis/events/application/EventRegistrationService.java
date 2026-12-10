package com.klabis.events.application;

import com.klabis.events.EventId;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.NonNull;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
public class EventRegistrationService implements EventRegistrationPort {

    private final EventRepository eventRepository;
    private final RegistrationEligibility eligibility;

    EventRegistrationService(EventRepository eventRepository, RegistrationEligibility eligibility) {
        this.eventRepository = eventRepository;
        this.eligibility = eligibility;
    }

    @Override
    public void registerMember(@NonNull EventId eventId, @NonNull MemberId memberId, Event.RegisterCommand command) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        if (eligibility.of(event, memberId).refusalOf(RegistrationAction.REGISTER).filter(Refusal.MEMBER_BLOCKED::equals).isPresent()) {
            throw new MemberRegistrationBlockedException(memberId);
        }

        event.registerMember(memberId, command);
        eventRepository.save(event);
    }

    @Override
    public void unregisterMember(@NonNull EventId eventId, @NonNull MemberId memberId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));

        event.unregisterMember(new Event.UnregisterMember(memberId));
        eventRepository.save(event);
    }

    @Override
    public void editRegistration(@NonNull EventId eventId, @NonNull MemberId memberId, Event.EditRegistrationCommand command) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));
        event.editRegistration(memberId, command);
        eventRepository.save(event);
    }

    @Override
    public void excuseRegistration(@NonNull EventId eventId, @NonNull MemberId memberId, @NonNull ExcuseReason reason) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));
        event.excuseRegistration(memberId, reason, LocalDate.now());
        eventRepository.save(event);
    }

    @Override
    public void withdrawExcuse(@NonNull EventId eventId, @NonNull MemberId memberId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));
        event.withdrawExcuse(memberId, LocalDate.now());
        eventRepository.save(event);
    }

    @Override
    public void markPresence(@NonNull EventId eventId, @NonNull MemberId memberId, boolean present) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));
        event.markPresence(memberId, present, LocalDate.now());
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

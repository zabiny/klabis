package com.klabis.events.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.common.concurrency.EntityTag;
import com.klabis.common.concurrency.OutdatedFormArea;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.events.EventId;
import com.klabis.events.domain.AllowedRegistrationWindow;
import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.events.domain.EventRepository;
import com.klabis.events.domain.ExcuseReason;
import com.klabis.events.domain.RegistrationNotFoundException;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.jmolecules.ddd.annotation.Service;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class EventRegistrationService implements EventRegistrationPort {

    private final EventRepository eventRepository;
    private final RegistrationEligibility eligibility;
    private final UnregisterReasonPolicy unregisterReasonPolicy;
    private final Clock clock;
    private final EventManagementPort eventManagement;
    private final Members members;
    private final AuthorizationEvaluator authorizationEvaluator;
    private final EventActingCapacity actingCapacity;
    private final ConcurrencyConflicts concurrencyConflicts;

    EventRegistrationService(EventRepository eventRepository, RegistrationEligibility eligibility,
                             UnregisterReasonPolicy unregisterReasonPolicy, Clock clock,
                             EventManagementPort eventManagement, Members members,
                             AuthorizationEvaluator authorizationEvaluator, EventActingCapacity actingCapacity,
                             ConcurrencyConflicts concurrencyConflicts) {
        this.eventRepository = eventRepository;
        this.eligibility = eligibility;
        this.unregisterReasonPolicy = unregisterReasonPolicy;
        this.clock = clock;
        this.eventManagement = eventManagement;
        this.members = members;
        this.authorizationEvaluator = authorizationEvaluator;
        this.actingCapacity = actingCapacity;
        this.concurrencyConflicts = concurrencyConflicts;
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
    public void editRegistration(@NonNull EventId eventId, @NonNull MemberId memberId, Event.EditRegistrationCommand command,
                                 @NonNull UserId actor, @Nullable EntityTag openedWith) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EventNotFoundException(eventId));
        // Without a registration there is nothing to compare; the edit then reports that it is missing
        if (openedWith != null) {
            event.registrationFormValues(memberId).ifPresent(current -> concurrencyConflicts.requireCurrentForm(
                    OutdatedFormArea.REGISTRATION, eventId.value() + "/" + memberId.uuid(), openedWith,
                    EntityTag.of(current.fingerprint())));
        }
        event.editRegistration(memberId, command, eligibility.windowFor(event), actor);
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

    @Override
    @Transactional(readOnly = true)
    public RegistrationList listRegistrations(@NonNull EventId eventId, @Nullable String sort) {
        Event event = eventManagement.getEvent(eventId, false);
        List<EventRegistration> registrations = event.getRegistrations();
        Map<MemberId, MemberDto> memberIndex = members.findByIds(registrations.stream()
                .map(EventRegistration::memberId)
                .toList());

        boolean callerCanSortByRegistrationTime = actingCapacity.actsForEveryoneAt(event.getId());
        return new RegistrationList(event,
                RegistrationSorting.sort(registrations, memberIndex, event, sort, callerCanSortByRegistrationTime),
                memberIndex);
    }

    @Override
    @Transactional(readOnly = true)
    public RegistrationDefaults registrationDefaults(@NonNull EventId eventId, @NonNull MemberId memberId) {
        // Not covered by the operation's authorities: EVENTS_MANAGE_REGISTRATIONS over the event lets a
        // coordinator read registrations, but the defaults expose the name and SI card of any member,
        // registered or not, so registering rights over that member are required.
        if (!authorizationEvaluator.has(Authority.EVENTS_REGISTER_MEMBER, TargetRef.member(memberId.uuid()))) {
            throw new AccessDeniedException(
                    "Not authorized to request registration defaults for member " + memberId.uuid());
        }
        MemberDto member = members.findById(memberId)
                .orElseThrow(() -> new IllegalStateException("Member not found: " + memberId));
        return new RegistrationDefaults(eventManagement.getEvent(eventId, false), member);
    }

    @Override
    @Transactional(readOnly = true)
    public RegistrationDetail getRegistration(@NonNull EventId eventId, @NonNull MemberId memberId) {
        Event event = eventManagement.getEvent(eventId, false);
        EventRegistration registration = event.findRegistration(memberId)
                .orElseThrow(() -> new RegistrationNotFoundException(memberId, eventId));
        MemberDto member = members.findById(memberId)
                .orElseThrow(() -> new IllegalStateException("Member not found for registration: " + memberId));
        return new RegistrationDetail(event, registration, member);
    }

}

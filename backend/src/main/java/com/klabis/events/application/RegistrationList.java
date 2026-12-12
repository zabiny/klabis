package com.klabis.events.application;

import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberId;

import java.util.List;
import java.util.Map;

public record RegistrationList(Event event, List<EventRegistration> registrations,
                               Map<MemberId, MemberDto> members) {
}

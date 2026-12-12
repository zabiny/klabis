package com.klabis.events.application;

import com.klabis.events.domain.Event;
import com.klabis.events.domain.EventRegistration;
import com.klabis.members.MemberDto;

public record RegistrationDetail(Event event, EventRegistration registration, MemberDto member) {
}

package com.klabis.events.application;

import com.klabis.events.domain.Event;
import com.klabis.members.MemberDto;

public record RegistrationDefaults(Event event, MemberDto member) {
}

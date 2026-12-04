package com.klabis.events.application;

import java.util.Map;
import java.util.Optional;

public record RegistrationOptions(Map<RegistrationAction, Refusal> refused) {

    public RegistrationOptions {
        refused = Map.copyOf(refused);
    }

    public boolean allows(RegistrationAction action) {
        return !refused.containsKey(action);
    }

    public Optional<Refusal> refusalOf(RegistrationAction action) {
        return Optional.ofNullable(refused.get(action));
    }
}

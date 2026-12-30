package com.klabis.sync.application;

import java.util.function.Predicate;

/**
 * Hands {@link SyncFailurePolicy} to the {@code sync-adapter} circuit breaker: Resilience4j instantiates
 * the class named by {@code ignore-exception-predicate} in {@code application.yml}, so it has to be public.
 */
public final class SyncBreakerIgnorePredicate implements Predicate<Throwable> {

    @Override
    public boolean test(Throwable failure) {
        return SyncFailurePolicy.ignoredByBreaker(failure);
    }
}

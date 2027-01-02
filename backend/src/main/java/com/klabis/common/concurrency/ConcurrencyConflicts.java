package com.klabis.common.concurrency;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Logs and counts every refused change of data, to show how often changes collide in real use.
 * <p>
 * A {@link MeterBinder}, so that it needs no registry to be created: the persistence layer depends on it, and the
 * registry is not available in every context. Without one a conflict is only logged.
 * <p>
 * Callers pass identifiers and versions or fingerprints only, never values of the data, which may be personal.
 * Fingerprints are not logged.
 */
@Component
public class ConcurrencyConflicts implements MeterBinder {

    public static final String METRIC_NAME = "klabis.concurrency.conflicts";

    private static final Logger LOG = LoggerFactory.getLogger(ConcurrencyConflicts.class);
    private static final String SAME_MOMENT = "same-moment";
    private static final String OUTDATED_FORM = "outdated-form";
    private static final Pattern VERSION = Pattern.compile("\"[0-9]{1,18}\"");

    private final Set<String> sameMomentAreas = ConcurrentHashMap.newKeySet();
    private volatile MeterRegistry registry;

    @Override
    public synchronized void bindTo(MeterRegistry meterRegistry) {
        this.registry = meterRegistry;
        // A counter which first appears with its first conflict would lose that conflict in Prometheus increase()
        for (OutdatedFormArea area : OutdatedFormArea.values()) {
            counter(meterRegistry, areaOf(area), OUTDATED_FORM);
        }
        sameMomentAreas.forEach(area -> counter(meterRegistry, area, SAME_MOMENT));
    }

    /**
     * Announces a stored class whose saving can be refused, so that its counter exists before the first conflict.
     */
    public synchronized void expectSameMoment(Class<?> storedClass) {
        String area = areaOf(storedClass);
        sameMomentAreas.add(area);
        if (registry != null) {
            counter(registry, area, SAME_MOMENT);
        }
    }

    public void sameMoment(Class<?> storedClass, Object id, Object version) {
        String area = areaOf(storedClass);
        LOG.warn("Update conflict: area={}, kind={}, operation={}, id={}, version={}",
                area, SAME_MOMENT, operation(), id, version);
        count(area, SAME_MOMENT);
    }

    /**
     * @param openedWith   the {@code If-Match} header as the client wrote it
     * @param currentState the quoted version or fingerprint of the data now
     */
    public void outdatedForm(OutdatedFormArea formArea, Object id, String openedWith, String currentState) {
        String area = areaOf(formArea);
        // A fingerprint, even its start, would let the values it was made from, e.g. an SI card number, be found by
        // trying them, so only versions are logged
        String versions = "";
        if (VERSION.matcher(currentState).matches()) {
            // The client writes the header, so nothing but a version goes to the log
            String formVersion = VERSION.matcher(openedWith).matches() ? openedWith : "malformed";
            versions = ", formVersion=" + formVersion + ", currentVersion=" + currentState;
        }
        LOG.warn("Update conflict: area={}, kind={}, operation={}, id={}{}",
                area, OUTDATED_FORM, operation(), id, versions);
        count(area, OUTDATED_FORM);
    }

    private void count(String area, String kind) {
        MeterRegistry current = registry;
        if (current != null) {
            counter(current, area, kind).increment();
        }
    }

    private static Counter counter(MeterRegistry registry, String area, String kind) {
        return Counter.builder(METRIC_NAME)
                .description("Changes refused because the data changed meanwhile")
                .tag("area", area)
                .tag("kind", kind)
                .register(registry);
    }

    // The request set by RequestLoggingFilter, e.g. "POST /events/{id}/registrations"; background work has none
    private static String operation() {
        String request = MDC.get("requestContext");
        return request != null ? request : Thread.currentThread().getName();
    }

    private static String areaOf(OutdatedFormArea area) {
        return area.name().toLowerCase(Locale.ROOT);
    }

    // EventTypeMemento -> event-type
    private static String areaOf(Class<?> storedClass) {
        return storedClass.getSimpleName()
                .replaceFirst("Memento$", "")
                .replaceAll("(?<=[a-z0-9])(?=[A-Z])", "-")
                .toLowerCase(Locale.ROOT);
    }
}

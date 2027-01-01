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
 */
@Component
public class ConcurrencyConflicts implements MeterBinder {

    public static final String METRIC_NAME = "klabis.concurrency.conflicts";

    private static final Logger LOG = LoggerFactory.getLogger(ConcurrencyConflicts.class);
    private static final String SAME_MOMENT = "same-moment";
    private static final String OUTDATED_FORM = "outdated-form";
    private static final Pattern VERSION_OR_FINGERPRINT = Pattern.compile("\"[0-9a-f]{1,64}\"");
    private static final int LOGGED_FINGERPRINT_LENGTH = 8;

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
     * Refuses an edit based on data which changed after the form was opened. Call it in the transaction which
     * saves the change, with the state loaded there.
     *
     * @throws OutdatedFormException after recording the conflict
     */
    public void requireCurrentForm(OutdatedFormArea area, Object id, EntityTag openedWith, EntityTag current) {
        if (!openedWith.equals(current)) {
            // The client writes the header, so only what can be a version or fingerprint goes to the log
            String formVersion = VERSION_OR_FINGERPRINT.matcher(openedWith.headerValue()).matches()
                    ? shortened(openedWith) : "malformed";
            outdatedForm(area, id, formVersion, shortened(current));
            throw new OutdatedFormException();
        }
    }

    // A whole fingerprint would let the values it was made from, e.g. an SI card number, be found by trying them
    private static String shortened(EntityTag tag) {
        String value = tag.headerValue().replace("\"", "");
        return value.length() <= LOGGED_FINGERPRINT_LENGTH
                ? tag.headerValue() : "\"" + value.substring(0, LOGGED_FINGERPRINT_LENGTH) + "\"";
    }

    private void outdatedForm(OutdatedFormArea formArea, Object id, String formVersion, String currentVersion) {
        String area = areaOf(formArea);
        LOG.warn("Update conflict: area={}, kind={}, operation={}, id={}, formVersion={}, currentVersion={}",
                area, OUTDATED_FORM, operation(), id, formVersion, currentVersion);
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

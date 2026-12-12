package com.klabis.sync.domain;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a {@link SyncProjection} component as a write-time-only value: it travels on the projection instance
 * from {@code readExternal} to {@code createLocal} / {@code applyToLocal}, but is not part of the synchronised
 * data. It is left out of the canonical JSON, the hash, the stored snapshot and the field diffs, and is not read
 * back from stored JSON (it is {@code null} or the type default on a stored projection).
 * <p>
 * Never use it for a field the external system owns.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.RECORD_COMPONENT, ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
public @interface SyncTransient {
}

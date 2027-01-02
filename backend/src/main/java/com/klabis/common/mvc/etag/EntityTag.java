package com.klabis.common.mvc.etag;

import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

/**
 * State of the data of an edit form, as carried by the headers {@code ETag} and {@code If-Match}: a version or a
 * fingerprint, which the client returns without knowing what it is.
 * <p>
 * Only a single quoted tag is understood. {@code *}, lists and unquoted values equal no current state, so such a
 * request is refused instead of being saved unchecked.
 *
 * @param headerValue the tag as written in the header, quotes included
 */
public record EntityTag(String headerValue) {

    public static EntityTag of(Object state) {
        Assert.notNull(state, "state is required");
        return new EntityTag("\"" + state + "\"");
    }

    /**
     * @see Fingerprint#of(Record)
     */
    public static EntityTag fingerprintOf(Record values) {
        return of(Fingerprint.of(values));
    }

    /**
     * The weak form is accepted, because a proxy compressing responses may turn {@code "3"} into {@code W/"3"}.
     */
    public static EntityTag fromIfMatch(String header) {
        return new EntityTag(header.startsWith("W/") ? header.substring(2) : header);
    }

    /**
     * @throws MissingIfMatchException when there is no header, so that forgetting it cannot switch the check off
     */
    public static EntityTag required(@Nullable String ifMatch) {
        if (ifMatch == null) {
            throw new MissingIfMatchException();
        }
        return fromIfMatch(ifMatch);
    }
}

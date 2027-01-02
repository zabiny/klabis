package com.klabis.common.mvc.etag;

import com.klabis.common.mvc.MvcComponent;
import org.jspecify.annotations.Nullable;
import org.springframework.web.context.annotation.RequestScope;

import java.util.Optional;

/**
 * Holds the {@code ETag} of the data an edit form is filled with, until the response of the current request is written.
 * <p>
 * Use this instead of {@code ResponseEntity.eTag()}: with that Spring answers a conditional read by 304 or 412 on its
 * own, although the response carries more than the tag covers (links, permissions, related data). The header is added
 * by {@link EditStateETagAdvice} after that check, so the tag serves only for {@code If-Match}.
 */
@MvcComponent
@RequestScope
public class EditStateETag {

    private @Nullable EntityTag tag;

    public void send(EntityTag tag) {
        this.tag = tag;
    }

    public Optional<EntityTag> tag() {
        return Optional.ofNullable(tag);
    }
}

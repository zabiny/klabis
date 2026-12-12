package com.klabis.sync.infrastructure;

import com.klabis.sync.domain.SyncTransient;
import tools.jackson.databind.cfg.MapperConfig;
import tools.jackson.databind.introspect.AnnotatedMember;
import tools.jackson.databind.introspect.JacksonAnnotationIntrospector;

/**
 * Treats {@link SyncTransient} exactly like {@code @JsonIgnore}, so projections stay free of Jackson types.
 */
class SyncTransientIntrospector extends JacksonAnnotationIntrospector {

    @Override
    public boolean hasIgnoreMarker(MapperConfig<?> config, AnnotatedMember member) {
        return member.hasAnnotation(SyncTransient.class) || super.hasIgnoreMarker(config, member);
    }
}

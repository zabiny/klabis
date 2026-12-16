package com.klabis;

import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.modulith.core.ApplicationModules;

import java.io.IOException;

/**
 * Excludes every type that belongs to a Modulith module, so that only the shared kernel ({@code com.klabis.common})
 * and other non-module packages remain in a component scan.
 */
class ModuleTypesExcludeFilter extends TypeExcludeFilter {

    private static final class ModulesHolder {
        static final ApplicationModules MODULES = ApplicationModules.of(KlabisApplication.class);
    }

    @Override
    public boolean match(MetadataReader reader, MetadataReaderFactory factory) throws IOException {
        String className = reader.getClassMetadata().getClassName();
        return ModulesHolder.MODULES.stream().anyMatch(module -> module.contains(className));
    }

    @Override
    public boolean equals(Object obj) {
        return obj != null && obj.getClass() == getClass();
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}

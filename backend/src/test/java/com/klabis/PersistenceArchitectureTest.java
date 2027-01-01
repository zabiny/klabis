package com.klabis;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.ResolvableType;
import org.springframework.data.annotation.Version;
import org.springframework.data.repository.Repository;
import org.springframework.util.ReflectionUtils;

import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

class PersistenceArchitectureTest {

    // Only ever inserted, so there is no earlier version to protect.
    private static final Set<String> AGGREGATES_WITHOUT_VERSION = Set.of("SyncAttemptMemento");

    // Stored through a repository, but not aggregates.
    private static final Set<String> NOT_AGGREGATES = Set.of(
            "SystemSettingMemento",
            "BirthNumberAuditLogMemento",
            "MemberRegistrationBlockMemento",
            "SyncScheduleMemento");

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.klabis");

    @Test
    @DisplayName("the stored form of every aggregate has a version")
    void storedFormOfEveryAggregateShouldHaveVersion() {
        Set<String> withoutVersion = new TreeSet<>();
        Set<String> storedForms = new TreeSet<>();
        for (JavaClass repository : CLASSES) {
            if (!repository.isInterface() || !repository.isAssignableTo(Repository.class)) {
                continue;
            }
            Class<?> storedForm = ResolvableType.forClass(repository.reflect())
                    .as(Repository.class)
                    .resolveGeneric(0);
            storedForms.add(storedForm.getSimpleName());
            if (!hasVersion(storedForm)) {
                withoutVersion.add(storedForm.getSimpleName());
            }
        }
        withoutVersion.removeAll(NOT_AGGREGATES);

        assertThat(storedForms).containsAll(NOT_AGGREGATES).containsAll(AGGREGATES_WITHOUT_VERSION);
        assertThat(withoutVersion).containsExactlyElementsOf(AGGREGATES_WITHOUT_VERSION);
    }

    private static boolean hasVersion(Class<?> storedForm) {
        boolean[] found = {false};
        ReflectionUtils.doWithFields(storedForm,
                field -> found[0] |= field.isAnnotationPresent(Version.class));
        return found[0];
    }
}

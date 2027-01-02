package com.klabis;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.Schedules;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

/**
 * ArchUnit tests verifying correct layer dependency direction in hexagonal architecture.
 *
 * <p>Enforced rules:
 * <ul>
 *   <li>Domain layer must not depend on application or infrastructure layers</li>
 *   <li>Application layer must not depend on infrastructure layer</li>
 *   <li>Domain and application layers know nothing about ETags and outdated forms</li>
 *   <li>Only the JobRunr adapter depends on JobRunr</li>
 * </ul>
 */
// replace with jMolecules CleanArchitecture/Hexagonal architecture test (annotations of layers)
@DisplayName("Layer Architecture Tests")
class LayerArchitectureTest {

    private static JavaClasses classes;

    @BeforeAll
    static void setUp() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.klabis");
    }

    @Test
    @DisplayName("Domain layer should not depend on application layer")
    void domainLayerShouldNotDependOnApplicationLayer() {
        noClasses()
                .that().resideInAPackage("..domain..")
                .should().dependOnClassesThat()
                .resideInAPackage("..application..")
                .because("Domain layer must not depend on application layer — dependency direction is application → domain")
                .check(classes);
    }

    @Test
    @DisplayName("Domain layer should not depend on infrastructure layer")
    void domainLayerShouldNotDependOnInfrastructureLayer() {
        noClasses()
                .that().resideInAPackage("..domain..")
                .should().dependOnClassesThat()
                .resideInAPackage("..infrastructure..")
                .because("Domain layer must not depend on infrastructure layer — dependency direction is infrastructure → domain")
                .check(classes);
    }

    @Test
    @DisplayName("Application layer should not depend on infrastructure layer")
    void applicationLayerShouldNotDependOnInfrastructureLayer() {
        noClasses()
                .that().resideInAPackage("..application..")
                .should().dependOnClassesThat()
                .resideInAPackage("..infrastructure..")
                .because("Application layer must not depend on infrastructure layer — dependency direction is infrastructure → application")
                .check(classes);
    }

    @Test
    @DisplayName("Domain layer should not depend on Jackson/JSON classes")
    void domainLayerShouldNotDependOnJackson() {
        noClasses()
                .that().resideInAPackage("..domain..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("com.fasterxml.jackson..", "tools.jackson..", "org.json..", "jakarta.json..")
                .because("Domain layer must not depend on serialization frameworks — domain objects are pure business logic")
                .check(classes);
    }

    @Test
    @DisplayName("Application layer should not depend on Jackson/JSON classes")
    void applicationLayerShouldNotDependOnJackson() {
        noClasses()
                .that().resideInAPackage("..application..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("com.fasterxml.jackson..", "tools.jackson..", "org.json..", "jakarta.json..")
                .because("Application layer must not depend on serialization frameworks — serialization belongs to infrastructure layer")
                .check(classes);
    }

    @Test
    @DisplayName("Domain and application layers should not depend on the handling of ETags")
    void domainAndApplicationLayersShouldNotDependOnETags() {
        noClasses()
                .that().resideInAnyPackage("..domain..", "..application..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("com.klabis.common.mvc.etag..", "com.klabis.common.concurrency..")
                .because("ETag and If-Match are a concern of the REST adapter: pass the application service "
                        + "a function of the change and compare there")
                .check(classes);
    }

    @Test
    @DisplayName("Only the JobRunr adapter should depend on JobRunr")
    void onlyJobRunrAdapterShouldDependOnJobRunr() {
        noClasses()
                .that().resideOutsideOfPackage("com.klabis.common.scheduling.infrastructure.jobrunr..")
                .should().dependOnClassesThat().resideInAPackage("org.jobrunr..")
                .because("the scheduling library stays replaceable behind the JobEngine port; "
                        + "declare jobs with @ScheduledJob")
                .check(classes);
    }

    @Test
    @DisplayName("Methods should not use Spring's @Scheduled")
    void methodsShouldNotUseSpringScheduled() {
        noMethods()
                .should().beAnnotatedWith(Scheduled.class)
                .orShould().beAnnotatedWith(Schedules.class)
                .because("such a job would bypass the one-at-a-time order, the run state and the traces of jobs; "
                        + "declare jobs with @ScheduledJob")
                .check(classes);
    }
}

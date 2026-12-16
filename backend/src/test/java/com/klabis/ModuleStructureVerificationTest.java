package com.klabis;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.core.VerificationOptions;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Spring Modulith module structure verification test.
 *
 * <p><b>Purpose:</b> FRAMEWORK TEST - Verifies Spring Modulith module detection works correctly
 * and enforces architectural modularity at build time.
 *
 * <p><b>Business Value:</b> Ensures architectural modularity is enforced at build time,
 * preventing violations of module boundaries and maintaining clean architecture.
 *
 * <p><b>What It Tests:</b>
 * <ul>
 *   <li>Spring Modulith detects modules correctly from package structure</li>
 *   <li>No circular dependencies between modules exist</li>
 *   <li>No architectural violations across module boundaries</li>
 *   <li>Module structure follows Spring Modulith conventions</li>
 * </ul>
 *
 * <p><b>Rules:</b>
 * <ul>
 *   <li>{@code com.klabis.common} is not a module and depends on no module. Modules may use it freely;
 *       it must never reference a module type.</li>
 *   <li>{@code *.infrastructure.restapi} packages are module-private. No module references another module's
 *       controllers, generated {@code *Api} interfaces or response DTOs.</li>
 *   <li>Cross-module HAL links and HAL-FORMS options go through ports in the target module's root package
 *       ({@code MemberLinks}, {@code EventLinks}, {@code TrainingGroupLinks}, {@code SyncLinks}), implemented by an
 *       adapter in the target module's {@code restapi}.</li>
 *   <li>Links on member resources owned by other modules are added through {@code MemberLinkContributor}
 *       implementations instead of processors on the members response DTOs.</li>
 * </ul>
 *
 * <p><b>References:</b>
 * <ul>
 *   <li><a href="https://docs.spring.io/spring-modulith/reference/#_architecture_verification">Spring Modulith Architecture Verification</a></li>
 *   <li><a href="https://docs.spring.io/spring-modulith/reference/#_module_dependencies">Module Dependencies</a></li>
 * </ul>
 *
 * @see ApplicationModules
 * @see KlabisApplication
 */
@DisplayName("Framework: Spring Modulith Module Structure Verification")
class ModuleStructureVerificationTest {

    /**
     * Verifies module structure for architectural violations.
     *
     * <p>This test instantiates {@link ApplicationModules} using Spring Modulith's
     * module detection and calls {@link ApplicationModules#verify()} to check for:
     * <ul>
     *   <li>Circular dependencies between modules</li>
     *   <li>Direct method calls across module boundaries (should use events)</li>
     *   <li>Package structure violations</li>
     *   <li>Dependency violations</li>
     * </ul>
     *
     * <p><b>Current Status (Iteration 12):</b>
     * <ul>
     *   <li><span style="color:green">✓ CIRCULAR DEPENDENCY RESOLVED</span> - The members → users → members cycle has been broken</li>
     *   <li><span style="color:orange">⚠ NON-EXPOSED TYPES</span> - Some modules use types from other modules that aren't in public `api` packages</li>
     * </ul>
     *
     * <p><b>Known Violations (Technical Debt):</b>
     * <ul>
     *   <li>members depends on common.users (Authority, UserId — shared kernel value objects)</li>
     *   <li>members depends on common.email (EmailService, EmailTemplate, ThymeleafTemplateRenderer)</li>
     *   <li>events depends on members.application (Members - public query API for member data)</li>
     * </ul>
     *
     * <p><b>Future Work:</b> To fully resolve these violations, either:
     * <ol>
     *   <li>Move shared types to `api` packages within each module, or</li>
     *   <li>Further refactor to use event-driven communication where possible</li>
     * </ol>
     *
     * <p><b>oris module (openspec {@code relocate-oris-event-sync-adapter}):</b>
     * {@code com.klabis.oris} is declared as an {@code @ApplicationModule} (not
     * {@code OPEN}). It previously had four inbound imports from {@code events.domain}
     * plus an {@code events → oris} edge (via {@code @OrisIntegrationComponent}, then
     * defined in {@code com.klabis.oris}); both are now gone — {@code oris} has no outbound
     * edge into {@code events} at all. The contract it needs is
     * {@code oris.application.ImportedOrisEventsPort}, owned by {@code oris} and implemented
     * by {@code events}, so the dependency runs {@code events → oris}, not the reverse,
     * and this test enforces that boundary rather than assuming it. The ORIS
     * synchronisation adapter that used to justify the edge now lives inside
     * {@code events.infrastructure.orissync} as a module-internal collaborator of
     * {@code events}, implementing {@code sync}'s {@code SynchronizationAdapter} port, so
     * it never crosses into {@code oris} at all. The generated {@code OrisImportApi},
     * {@code OrisEventSummary} and {@code OrisEventSummaryBuilder} sit in the module's
     * root package and stay exposed to Spring MVC under the plain declaration —
     * verified via {@code OrisControllerTest} (a {@code @WebMvcTest} slice), so
     * {@code Type.OPEN} was not needed.
     *
     * <p>If violations are detected, the test will fail with a detailed error message
     * describing the architectural problems.
     *
     * <p><b>Note:</b> With the {@code detection-strategy: explicitly-annotated} configuration,
     * only packages annotated with {@code @ApplicationModule} are detected as modules.
     * The {@code common} package is NOT a module, so its types can be used freely across
     * all modules without "non-exposed type" violations.
     *
     * <p><b>Resolution:</b>
     * <ul>
     *   <li>Added {@code detection-strategy: explicitly-annotated} to application.yml</li>
     *   <li>Created package-info.java with {@code @ApplicationModule} for config, members, users</li>
     *   <li>Left common as a regular package (NOT a module) - no violations for its types</li>
     *   <li>Circular dependency already resolved in earlier refactoring</li>
     * </ul>
     */
    @Test
    @DisplayName("verifies module structure for architectural violations")
    void verifiesModuleStructure() {
        // When: Create ApplicationModules and verify structure
        ApplicationModules modules = ApplicationModules.of(KlabisApplication.class);

        // Then: No architectural violations should exist. The jMolecules DDD and hexagonal rules that Modulith adds
        // by default run unfrozen in JMoleculesArchitectureTest, so they are not repeated here.
        assertThatCode(() -> modules.verify(VerificationOptions.defaults().withoutAdditionalVerifications()))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("common depends on no module")
    void commonDependsOnNoModule() {
        String[] modulePackages = ApplicationModules.of(KlabisApplication.class).stream()
                .map(module -> module.getBasePackage().getName() + "..")
                .toArray(String[]::new);

        noClasses()
                .that().resideInAPackage("com.klabis.common..")
                .should().dependOnClassesThat().resideInAnyPackage(modulePackages)
                .because("common is not a Modulith module, so Modulith does not verify its dependencies")
                .check(new ClassFileImporter()
                        .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                        .importPackages("com.klabis.common"));
    }

    /**
     * Prints detected module structure for debugging purposes.
     *
     * <p>This test outputs the detected module structure to help developers understand
     * how Spring Modulith has organized the application into modules.
     *
     * <p>Output includes:
     * <ul>
     *   <li>Detected module names</li>
     *   <li>Module dependencies</li>
     *   <li>Package structure</li>
     *   <li>Public module API (types exposed to other modules)</li>
     * </ul>
     *
     * <p>This test always passes and is purely informational.
     */
    @Test
    @DisplayName("prints detected module structure for debugging")
    void printsModuleStructure() {
        // Given: ApplicationModules instance
        ApplicationModules modules = ApplicationModules.of(KlabisApplication.class);

        // When: Print module structure to console
        System.out.println("=".repeat(80));
        System.out.println("SPRING MODULITH MODULE STRUCTURE");
        System.out.println("=".repeat(80));
        modules.forEach(System.out::println);
        System.out.println("=".repeat(80));

        // Then: Output should show expected modules (members, users, common, config)
        // This test always passes - it's purely informational
    }
}

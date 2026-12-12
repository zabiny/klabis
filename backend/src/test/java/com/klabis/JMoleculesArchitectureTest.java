package com.klabis;

import com.klabis.common.ApplicationClock;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.library.freeze.FreezingArchRule;
import org.jmolecules.architecture.hexagonal.Application;
import org.jmolecules.architecture.hexagonal.Port;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jmolecules.archunit.JMoleculesArchitectureRules;
import org.jmolecules.archunit.JMoleculesDddRules;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.annotation.Annotation;
import java.time.Clock;
import java.time.InstantSource;
import java.util.stream.Stream;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.conditions.ArchConditions.be;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * ArchUnit tests verifying jMolecules architecture rules.
 *
 * <p>These tests use standard jMolecules ArchUnit integration to verify:
 * <ul>
 *   <li>DDD building blocks are properly used (aggregates, entities, value objects, repositories)</li>
 *   <li>Hexagonal architecture boundaries are respected (ports and adapters)</li>
 * </ul>
 *
 * <p>The hexagonal rules and the classification rules are frozen (ArchUnit {@link FreezingArchRule}): violations
 * that predate them live in {@code src/test/resources/archunit_store} and only new ones fail. Fixing a violation
 * removes it from the store; the store must be empty before the move-business-logic-out-of-infrastructure change
 * is archived.
 *
 * <p>Classification is read from jMolecules stereotypes (on the class, or on its package through
 * {@code package-info.java}) and from {@code implements} relations, never from class names.
 */
class JMoleculesArchitectureTest {

    private static JavaClasses classes;

    @BeforeAll
    static void setUp() {
        // Import all classes from the com.klabis package, excluding test classes
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.klabis");
    }

    /**
     * Verifies that DDD building blocks are used correctly.
     */
    @Test
    void dddBuildingBlocksShouldBeValid() {
        JMoleculesDddRules.all().check(classes);
    }

    /**
     * Verifies hexagonal architecture constraints.
     * <p>
     * Checks from JMoleculesArchitectureRules:
     * - Primary adapters may only access primary ports
     * - Secondary adapters may only access secondary ports
     * - Primary adapters must not depend on secondary adapters
     * - Ports define the application core interface
     */
    @Test
    void hexagonalArchitectureShouldBeRespected() {
        FreezingArchRule.freeze(JMoleculesArchitectureRules.ensureHexagonal().as("jMolecules hexagonal architecture")).check(classes);
    }

    @Test
    void everyInterfaceImplementedBySecondaryAdapterShouldBeSecondaryPort() {
        ArchRule rule = classes()
                .that(stereotype(SecondaryAdapter.class))
                .and().areNotInterfaces()
                .should(implementOnlyKlabisPorts())
                .as("Klabis interfaces implemented by a @SecondaryAdapter should be @SecondaryPort or @Port");

        FreezingArchRule.freeze(rule).check(classes);
    }

    @Test
    void everyInfrastructureClassShouldBeClassifiedAsAdapter() {
        ArchRule rule = classes()
                .that(topLevelInfrastructureClass())
                .should(be(stereotype(PrimaryAdapter.class).or(stereotype(SecondaryAdapter.class))))
                .as("Top-level classes in ..infrastructure.. should be @PrimaryAdapter or @SecondaryAdapter");

        FreezingArchRule.freeze(rule).check(classes);
    }

    @Test
    void infrastructureShouldNotContainApplicationClasses() {
        ArchRule rule = noClasses()
                .that(topLevelInfrastructureClass())
                .should(be(stereotype(Application.class)))
                .as("Top-level classes in ..infrastructure.. should not be @Application");

        FreezingArchRule.freeze(rule).check(classes);
    }

    @Test
    void applicationShouldNotDependOnOrisClient() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("com.klabis..application..")
                .should().dependOnClassesThat().resideInAPackage("com.dpolach.api.orisclient..")
                .as("com.klabis..application.. should not depend on com.dpolach.api.orisclient..");

        FreezingArchRule.freeze(rule).check(classes);
    }

    @Test
    void adaptersShouldNotDependOnClock() {
        ArchRule rule = noClasses()
                .that(stereotype(PrimaryAdapter.class).or(stereotype(SecondaryAdapter.class)))
                .should().dependOnClassesThat(assignableTo(Clock.class)
                        .or(assignableTo(InstantSource.class))
                        .or(assignableTo(ApplicationClock.class)))
                .as("Adapters (@PrimaryAdapter, @SecondaryAdapter) should not depend on Clock or ApplicationClock");

        FreezingArchRule.freeze(rule).check(classes);
    }

    @Test
    void adaptersShouldNotReadCurrentTime() {
        ArchRule rule = classes()
                .that(stereotype(PrimaryAdapter.class).or(stereotype(SecondaryAdapter.class)))
                .should(notReadCurrentTime())
                .as("Adapters (@PrimaryAdapter, @SecondaryAdapter) should not call java.time now(..)");

        FreezingArchRule.freeze(rule).check(classes);
    }

    private static ArchCondition<JavaClass> notReadCurrentTime() {
        return new ArchCondition<>("not read the current time") {
            @Override
            public void check(JavaClass adapter, ConditionEvents events) {
                Stream.concat(adapter.getMethodCallsFromSelf().stream(), adapter.getMethodReferencesFromSelf().stream())
                        .filter(access -> isJavaTimeNow(access) || isSystemCurrentTimeMillis(access))
                        .forEach(access -> events.add(SimpleConditionEvent.violated(access, access.getDescription())));
            }
        };
    }

    private static boolean isJavaTimeNow(JavaAccess<?> access) {
        return access.getTarget().getName().equals("now")
                && access.getTargetOwner().getPackageName().startsWith("java.time");
    }

    private static boolean isSystemCurrentTimeMillis(JavaAccess<?> access) {
        return access.getTarget().getName().equals("currentTimeMillis")
                && access.getTargetOwner().isEquivalentTo(System.class);
    }

    private static DescribedPredicate<JavaClass> topLevelInfrastructureClass() {
        return resideInAPackage("com.klabis..infrastructure..")
                .and(DescribedPredicate.describe("top-level class", c ->
                        c.getEnclosingClass().isEmpty() && !c.getModifiers().contains(JavaModifier.SYNTHETIC)))
                .as("top-level classes in ..infrastructure..");
    }

    private static ArchCondition<JavaClass> implementOnlyKlabisPorts() {
        return new ArchCondition<>("implement only interfaces that are @SecondaryPort or @Port") {
            @Override
            public void check(JavaClass adapter, ConditionEvents events) {
                adapter.getAllRawInterfaces().stream()
                        .filter(i -> i.getPackageName().startsWith("com.klabis"))
                        .filter(i -> !(stereotype(SecondaryPort.class).test(i) || directlyOrByPackage(i, Port.class)))
                        .forEach(i -> events.add(SimpleConditionEvent.violated(adapter,
                                adapter.getName() + " implements " + i.getName()
                                        + " which is neither @SecondaryPort nor @Port")));
            }
        };
    }

    /**
     * Class or package-level (meta-)annotation, the way jMolecules classifies a type.
     */
    private static DescribedPredicate<JavaClass> stereotype(Class<? extends Annotation> annotation) {
        return DescribedPredicate.describe("@" + annotation.getSimpleName() + " (class or package)",
                c -> c.isMetaAnnotatedWith(annotation) || c.getPackage().isMetaAnnotatedWith(annotation));
    }

    /**
     * Direct annotation only: {@code @PrimaryPort} is itself meta-annotated with {@code @Port} and must not match.
     */
    private static boolean directlyOrByPackage(JavaClass type, Class<? extends Annotation> annotation) {
        return type.isAnnotatedWith(annotation) || type.getPackage().isAnnotatedWith(annotation);
    }
}

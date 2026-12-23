package com.klabis;

import com.klabis.common.ApplicationClock;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.equivalentTo;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Keeps business time controllable (design.md D3 of the tm-01 clock-injection change).
 *
 * <p>Business rules and business timestamps read the current time from {@link com.klabis.common.ApplicationClock}
 * (domain objects) or from an injected {@link Clock} (beans). A direct {@code Instant.now()} /
 * {@code LocalDate.now()} bypasses both and therefore cannot be driven by the shared clock.
 *
 * <p>Category C technical time is allow-listed: password setup tokens, calendar feed tokens, the iCal feed DTSTAMP,
 * notification devices, the metrics aspect, job runs and the GDPR birth-number access audit must state when the event really
 * happened, so they deliberately stay on the real system clock.
 */
@DisplayName("Application clock architecture")
class ApplicationClockArchitectureTest {

    private static final List<Class<?>> TIME_TYPES = List.of(
            Instant.class, LocalDate.class, LocalDateTime.class, ZonedDateTime.class,
            OffsetDateTime.class, LocalTime.class, Year.class, YearMonth.class);

    private static final Set<String> TECHNICAL_TIME_ALLOW_LIST = Set.of(
            // Documentation-only entry per tm-01 design D3: ApplicationClock's only now() call passes a Clock, so this
            // rule would never flag it. It lives here so the allow-list mirrors D3.
            "com.klabis.common.ApplicationClock",
            "com.klabis.common.users.domain.PasswordSetupToken",
            // The cleanup cut-off states when expired tokens really are expired; the repository adapter takes it as a parameter.
            "com.klabis.common.users.application.PasswordSetupServiceImpl",
            "com.klabis.calendar.domain.CalendarFeedToken",
            // DTSTAMP of the iCal feed states when the file was really generated; the schedule window still uses
            // the injected Clock.
            "com.klabis.calendar.application.IcalFeedService",
            "com.klabis.notifications.domain.NotificationDevice",
            "com.klabis.common.observability.CustomMetricsTrackingAspect",
            "com.klabis.members.BirthNumberAccessedEvent",
            // Job engines plan in real time, so job runs are stamped with it (ADR-021).
            "com.klabis.common.scheduling.application.SchedulingClock");

    private static JavaClasses classes;

    @BeforeAll
    static void setUp() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.klabis");
    }

    @Test
    @DisplayName("the current time is read through ApplicationClock or an injected Clock, never through a direct now()")
    void currentTimeIsReadThroughApplicationClockOrInjectedClock() {
        noClasses()
                .that().resideInAPackage("com.klabis..")
                .and(not(areTechnicalTimeClasses()))
                .should().callMethodWhere(nowWithoutClockArgument())
                .because("a direct now() bypasses ApplicationClock and the injected Clock, so business time cannot be "
                        + "controlled; only category C technical time may read the real system clock (tm-01 design D3)")
                .check(classes);
    }

    @Test
    @DisplayName("the real system clock is only created by ApplicationClock")
    void realSystemClockIsOnlyCreatedByApplicationClock() {
        noClasses()
                .that().resideInAPackage("com.klabis..")
                .and(not(equivalentTo(ApplicationClock.class)))
                .should().callMethodWhere(staticSystemClockCall())
                .because("Clock.systemDefaultZone()/systemUTC() would feed a second, uncontrollable source of time into "
                        + "the application (e.g. LocalDate.now(Clock.systemUTC())); install a source through "
                        + "ApplicationClock instead (tm-01 design D3)")
                .check(classes);
    }

    private static DescribedPredicate<JavaClass> areTechnicalTimeClasses() {
        return DescribedPredicate.describe(
                "a category C technical-time class allow-listed in tm-01 design D3",
                type -> TECHNICAL_TIME_ALLOW_LIST.contains(type.getName()));
    }

    private static DescribedPredicate<JavaMethodCall> nowWithoutClockArgument() {
        DescribedPredicate<JavaClass> timeType = equivalentToAny(TIME_TYPES);
        return DescribedPredicate.describe(
                "now() without a Clock argument on Instant, LocalDate, LocalDateTime, ZonedDateTime, "
                        + "OffsetDateTime, LocalTime, Year or YearMonth",
                call -> "now".equals(call.getTarget().getName())
                        && timeType.test(call.getTarget().getOwner())
                        && call.getTarget().getRawParameterTypes().stream()
                        .noneMatch(parameter -> parameter.isEquivalentTo(Clock.class)));
    }

    private static DescribedPredicate<JavaMethodCall> staticSystemClockCall() {
        return DescribedPredicate.describe(
                "systemDefaultZone() or systemUTC() on java.time.Clock",
                call -> equivalentTo(Clock.class).test(call.getTarget().getOwner())
                        && ("systemDefaultZone".equals(call.getTarget().getName())
                        || "systemUTC".equals(call.getTarget().getName())));
    }

    private static DescribedPredicate<JavaClass> equivalentToAny(List<Class<?>> types) {
        DescribedPredicate<JavaClass> predicate = DescribedPredicate.alwaysFalse();
        for (Class<?> type : types) {
            predicate = predicate.or(equivalentTo(type));
        }
        return predicate.as("one of " + types.stream().map(Class::getSimpleName).sorted().toList());
    }
}

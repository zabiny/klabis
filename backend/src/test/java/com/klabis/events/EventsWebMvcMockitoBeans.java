package com.klabis.events;

import com.klabis.events.application.AccommodationListPort;
import com.klabis.events.application.AttendanceOverviewQuery;
import com.klabis.events.application.CategoryPresetManagementPort;
import com.klabis.events.application.DisciplineManagementPort;
import com.klabis.events.application.EventManagementPort;
import com.klabis.events.application.EventRankings;
import com.klabis.events.application.EventRegistrationPort;
import com.klabis.events.application.EventAccommodationPort;
import com.klabis.events.application.EventActingCapacity;
import com.klabis.events.application.EventTransportPort;
import com.klabis.events.application.EventTypeManagementPort;
import com.klabis.events.application.RankingLevelSource;
import com.klabis.events.application.MemberRegistrationSanctionPort;
import com.klabis.events.application.RegistrationEligibility;
import com.klabis.events.application.RegisteredListPort;
import com.klabis.events.application.RollCallPort;
import com.klabis.events.application.TransportListPort;
import com.klabis.events.application.RegistrationManagementQuery;
import com.klabis.groups.freegroup.application.LedFreeGroups;
import com.klabis.groups.traininggroup.application.TrainingGroupOfMembers;
import com.klabis.events.application.UnregisterReasonPolicy;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Mocks the ports required by the web beans of the events module (event, registration, event type, discipline
 * and category preset controllers, postprocessors) so that other modules' {@code @WebMvcTest} slices
 * can load them without the events application layer.
 * <p>
 * {@code OrisEventImportPort} is deliberately absent: it is injected as {@code Optional} and acts as a
 * feature flag. ORIS-gated controllers are not part of the test profile.
 * <p>
 * {@code EventActingCapacity}, {@code RegistrationEligibility}, {@code UnregisterReasonPolicy},
 * {@code RegistrationManagementQuery} and {@code EventRankings} are the real classes over the mocked ports.
 * <p>
 * Also requires {@code Members} (see members annotation), {@code FinanceAccountLinkSupport} (real bean,
 * loaded by adding {@code finance} to {@code extraIncludes}) and {@code SyncPairingLookup} (see sync annotation).
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Documented
@Import({EventActingCapacity.class, RegistrationEligibility.class, UnregisterReasonPolicy.class, RegistrationManagementQuery.class,
        EventRankings.class})
@MockitoBean(types = {
        AccommodationListPort.class,
        AttendanceOverviewQuery.class,
        EventManagementPort.class,
        EventRegistrationPort.class,
        EventAccommodationPort.class,
        EventTransportPort.class,
        EventTypeManagementPort.class,
        DisciplineManagementPort.class,
        CategoryPresetManagementPort.class,
        MemberRegistrationSanctionPort.class,
        RollCallPort.class,
        RegisteredListPort.class,
        TransportListPort.class,
        RankingLevelSource.class,
        TrainingGroupOfMembers.class,
        LedFreeGroups.class
})
public @interface EventsWebMvcMockitoBeans {
}

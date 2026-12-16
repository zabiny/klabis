package com.klabis.members;

import com.klabis.calendar.CalendarWebMvcMockitoBeans;
import com.klabis.common.CommonWebMvcMockitoBeans;
import com.klabis.events.EventsWebMvcMockitoBeans;
import com.klabis.finance.FinanceWebMvcMockitoBeans;
import com.klabis.groups.freegroup.FreeGroupWebMvcMockitoBeans;
import com.klabis.groups.traininggroup.TrainingGroupWebMvcMockitoBeans;
import com.klabis.sync.SyncWebMvcMockitoBeans;
import com.klabis.common.KlabisWebMvcSliceConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ModuleSlicing;
import org.springframework.test.context.ActiveProfiles;

import java.lang.annotation.*;

/**
 * Single shared {@code @WebMvcTest} context for all REST adapter tests of the members module.
 * <p>
 * STANDALONE slicing loads only members and shared {@code common}; {@code groups.freegroup}, {@code groups.traininggroup}, {@code calendar}, {@code events}, {@code finance} and {@code sync} are
 * added via {@code extraIncludes} because their processors add links to member responses. Every other
 * collaborator is a primary port mocked through the per-module {@code *WebMvcMockitoBeans}.
 * <p>
 * Optional / feature-flag beans (e.g. {@code MemberDiscoveryPort}) are deliberately mocked by none of the
 * group annotations; the tests that need them declare the mock themselves.
 * <p>
 * {@code UserDetailsService} stays mocked in {@link CommonWebMvcMockitoBeans}: it is security infrastructure.
 * <p>
 * Tests must stub mocks via {@code @Autowired} fields; a {@code @MockitoBean} declared in a test class
 * creates a new context and defeats the sharing.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Documented
@WebMvcTest
@ModuleSlicing(module = "members", extraIncludes = {"groups.freegroup", "groups.traininggroup", "calendar", "events", "finance", "sync"}, mode = ApplicationModuleTest.BootstrapMode.STANDALONE, verifyAutomatically = false)
@ActiveProfiles("test")
@Import(KlabisWebMvcSliceConfiguration.class)
@MembersWebMvcMockitoBeans
@CommonWebMvcMockitoBeans
@FreeGroupWebMvcMockitoBeans
@TrainingGroupWebMvcMockitoBeans
@CalendarWebMvcMockitoBeans
@EventsWebMvcMockitoBeans
@FinanceWebMvcMockitoBeans
@SyncWebMvcMockitoBeans
public @interface MembersWebMvcTest {
}

package com.klabis.calendar;

import com.klabis.common.CommonWebMvcMockitoBeans;
import com.klabis.members.MembersWebMvcMockitoBeans;
import com.klabis.sync.SyncWebMvcMockitoBeans;
import com.klabis.common.KlabisWebMvcSliceConfiguration;
import com.klabis.events.EventsWebMvcMockitoBeans;
import com.klabis.finance.FinanceWebMvcMockitoBeans;
import com.klabis.groups.traininggroup.TrainingGroupWebMvcMockitoBeans;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ModuleSlicing;
import org.springframework.test.context.ActiveProfiles;

import java.lang.annotation.*;

/**
 * Single shared {@code @WebMvcTest} context for all REST adapter tests of the calendar module.
 * <p>
 * STANDALONE slicing loads calendar and shared {@code common}; {@code members} is included because its
 * {@code @ActingMember} argument resolver is used by the calendar controller, and {@code sync} because members web
 * beans inject {@code SynchronizationPort}. {@code events} is included for the event link of calendar items, together with
 * the {@code finance} and {@code groups.traininggroup} beans its web layer depends on. Every collaborator is a primary port mocked
 * through the per-module {@code *WebMvcMockitoBeans}.
 * <p>
 * Tests must stub mocks via {@code @Autowired} fields; a {@code @MockitoBean} declared in a test class
 * creates a new context and defeats the sharing.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Documented
@WebMvcTest
@ModuleSlicing(module = "calendar", extraIncludes = {"members", "sync", "events", "finance", "groups.traininggroup"}, mode = ApplicationModuleTest.BootstrapMode.STANDALONE, verifyAutomatically = false)
@ActiveProfiles("test")
@Import(KlabisWebMvcSliceConfiguration.class)
@CalendarWebMvcMockitoBeans
@CommonWebMvcMockitoBeans
@MembersWebMvcMockitoBeans
@SyncWebMvcMockitoBeans
@EventsWebMvcMockitoBeans
@FinanceWebMvcMockitoBeans
@TrainingGroupWebMvcMockitoBeans
public @interface CalendarWebMvcTest {
}

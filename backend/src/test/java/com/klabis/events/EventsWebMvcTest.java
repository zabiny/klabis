package com.klabis.events;

import com.klabis.common.CommonWebMvcMockitoBeans;
import com.klabis.finance.FinanceWebMvcMockitoBeans;
import com.klabis.groups.traininggroup.TrainingGroupWebMvcMockitoBeans;
import com.klabis.members.MembersWebMvcMockitoBeans;
import com.klabis.sync.SyncWebMvcMockitoBeans;
import com.klabis.common.KlabisWebMvcSliceConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ModuleSlicing;
import org.springframework.test.context.ActiveProfiles;

import java.lang.annotation.*;

/**
 * Single shared {@code @WebMvcTest} context for all REST adapter tests of the events module.
 * <p>
 * STANDALONE slicing loads events and shared {@code common}; {@code members} is included because the
 * {@code Members} lookup and the {@code @ActingMember} argument resolver live there, {@code groups.traininggroup} because the registration management rows link to training groups, {@code sync} because
 * the event and discipline postprocessors use the {@code SyncLinks} bean, which depends on {@code SyncPairingLookup}, and {@code finance} because
 * {@code RegistrationRecordTransactionLinkProcessor} uses the real {@code FinanceAccountLinkSupport}.
 * Every collaborator is a primary port mocked through the per-module {@code *WebMvcMockitoBeans}.
 * <p>
 * The ORIS feature (profile {@code oris}) is not part of this context: {@code OrisEventImportPort} is
 * {@code Optional} and tests that need it declare it locally in a dedicated class.
 * <p>
 * Tests must stub mocks via {@code @Autowired} fields; a {@code @MockitoBean} declared in a test class
 * creates a new context and defeats the sharing.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Documented
@WebMvcTest
@ModuleSlicing(module = "events", extraIncludes = {"members", "sync", "finance", "groups.traininggroup"}, mode = ApplicationModuleTest.BootstrapMode.STANDALONE, verifyAutomatically = false)
@ActiveProfiles("test")
@Import(KlabisWebMvcSliceConfiguration.class)
@EventsWebMvcMockitoBeans
@CommonWebMvcMockitoBeans
@MembersWebMvcMockitoBeans
@SyncWebMvcMockitoBeans
@FinanceWebMvcMockitoBeans
@TrainingGroupWebMvcMockitoBeans
public @interface EventsWebMvcTest {
}

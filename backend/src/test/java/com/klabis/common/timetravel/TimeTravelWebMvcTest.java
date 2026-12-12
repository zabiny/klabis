package com.klabis.common.timetravel;

import com.klabis.common.CommonWebMvcMockitoBeans;
import com.klabis.common.KlabisWebMvcSliceConfiguration;
import com.klabis.common.timetravel.application.TimeTravel;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ModuleSlicing;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.lang.annotation.*;

/**
 * Shared {@code @WebMvcTest} context for the time-travel REST adapter. The adapter exists only with the profile
 * {@code time-travel}, so the context activates it next to {@code test}; the {@link TimeTravel} port is mocked.
 * <p>
 * Tests must stub mocks via {@code @Autowired} fields; a {@code @MockitoBean} declared in a test class
 * creates a new context and defeats the sharing.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Documented
@WebMvcTest
@ModuleSlicing(module = "common", mode = ApplicationModuleTest.BootstrapMode.STANDALONE, verifyAutomatically = false)
@ActiveProfiles({"test", "time-travel"})
@Import(KlabisWebMvcSliceConfiguration.class)
@CommonWebMvcMockitoBeans
@MockitoBean(types = TimeTravel.class)
public @interface TimeTravelWebMvcTest {
}

package com.klabis.common.scheduling.infrastructure.jobrunr;

import com.klabis.common.scheduling.application.RunTrigger;
import com.klabis.common.scheduling.application.ScheduledJobExecutor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

@DisplayName("ScheduledJobRequestHandler")
class ScheduledJobRequestHandlerTest {

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    @DisplayName("runs the job without the logging context of the request that started it")
    void runsWithoutLoggingContextOfRequest() {
        ScheduledJobExecutor executor = mock(ScheduledJobExecutor.class);
        AtomicReference<Map<String, String>> seenByJob = new AtomicReference<>();
        doAnswer(invocation -> {
            seenByJob.set(MDC.getCopyOfContextMap());
            return null;
        }).when(executor).execute("job", RunTrigger.BY_HAND);
        // the engine copies the context of the requesting thread to the thread of the job
        MDC.put("userId", "admin");
        MDC.put("threadOrRequest", "POST /scheduled-jobs/job/run");

        new ScheduledJobRequestHandler(executor).run(new ScheduledJobRequest("job", RunTrigger.BY_HAND));

        assertThat(seenByJob.get()).isNullOrEmpty();
    }
}

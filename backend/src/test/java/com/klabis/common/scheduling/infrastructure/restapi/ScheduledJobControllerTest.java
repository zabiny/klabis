package com.klabis.common.scheduling.infrastructure.restapi;

import com.klabis.common.CommonWebMvcTest;
import com.klabis.common.WithKlabisMockUser;
import com.klabis.common.scheduling.application.JobRun;
import com.klabis.common.scheduling.application.JobSchedule;
import com.klabis.common.scheduling.application.JobState;
import com.klabis.common.scheduling.application.ScheduledJobNotFoundException;
import com.klabis.common.scheduling.application.ScheduledJobOverview;
import com.klabis.common.scheduling.application.ScheduledJobsPort;
import com.klabis.common.users.Authority;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@CommonWebMvcTest
@DisplayName("ScheduledJobController")
class ScheduledJobControllerTest {

    private static final ScheduledJobOverview FAILED_CRON_JOB = new ScheduledJobOverview(
            "event-completion",
            new JobSchedule.Cron("0 0 2 * * *"),
            JobState.RUNNING,
            Instant.parse("2026-03-11T01:00:00Z"),
            new JobRun(Instant.parse("2026-03-10T01:00:00Z"), Duration.ofMillis(2500), JobRun.Result.FAILURE,
                    "IOException: disk is full"));

    private static final ScheduledJobOverview NEW_INTERVAL_JOB = new ScheduledJobOverview(
            "sync-due-scan", new JobSchedule.Interval(Duration.ofMinutes(15)), JobState.IDLE, null, null);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ScheduledJobsPort jobs;

    @Nested
    @DisplayName("GET /api/scheduled-jobs")
    class ListJobs {

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("lists the jobs with schedule, state, next and last run")
        void shouldListJobs() throws Exception {
            when(jobs.listJobs()).thenReturn(List.of(FAILED_CRON_JOB, NEW_INTERVAL_JOB));

            mockMvc.perform(get("/api/scheduled-jobs").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.self.href").value(endsWith("/api/scheduled-jobs")))
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList.length()").value(2))
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[0].id").value("event-completion"))
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[0].cron").value("0 0 2 * * *"))
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[0].interval").doesNotExist())
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[0].state").value("RUNNING"))
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[0].nextRunAt")
                            .value("2026-03-11T01:00:00Z"))
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[0].lastRun.startedAt")
                            .value("2026-03-10T01:00:00Z"))
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[0].lastRun.duration").value("PT2.5S"))
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[0].lastRun.result").value("FAILURE"))
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[0].lastRun.errorMessage")
                            .value("IOException: disk is full"))
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[0]._links.self.href")
                            .value(endsWith("/api/scheduled-jobs/event-completion")))
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[1].interval").value("PT15M"))
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[1].cron").doesNotExist())
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[1].state").value("IDLE"))
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[1].nextRunAt").doesNotExist())
                    .andExpect(jsonPath("$._embedded.scheduledJobResponseList[1].lastRun").doesNotExist());
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.MEMBERS_MANAGE)
        @DisplayName("is forbidden for a user who is not a system administrator")
        void shouldRejectNonAdministrator() throws Exception {
            mockMvc.perform(get("/api/scheduled-jobs").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(jobs);
        }
    }

    @Nested
    @DisplayName("GET /api/scheduled-jobs/{jobId}")
    class GetJob {

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("gives one job")
        void shouldGiveJob() throws Exception {
            when(jobs.getJob("sync-due-scan")).thenReturn(NEW_INTERVAL_JOB);

            mockMvc.perform(get("/api/scheduled-jobs/sync-due-scan").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value("sync-due-scan"))
                    .andExpect(jsonPath("$.interval").value("PT15M"))
                    .andExpect(jsonPath("$._links.self.href").value(endsWith("/api/scheduled-jobs/sync-due-scan")))
                    .andExpect(jsonPath("$._templates").doesNotExist());

            verify(jobs).getJob("sync-due-scan");
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("answers 404 with its error type for an unknown job")
        void shouldAnswerNotFound() throws Exception {
            when(jobs.getJob("no-such-job")).thenThrow(new ScheduledJobNotFoundException("no-such-job"));

            mockMvc.perform(get("/api/scheduled-jobs/no-such-job").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.type").value("/errors/scheduled-job-not-found"));
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.MEMBERS_MANAGE)
        @DisplayName("is forbidden for a user who is not a system administrator")
        void shouldRejectNonAdministrator() throws Exception {
            mockMvc.perform(get("/api/scheduled-jobs/sync-due-scan").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isForbidden());

            verifyNoInteractions(jobs);
        }
    }

    @Nested
    @DisplayName("GET /api (root)")
    class RootLink {

        @Test
        @WithKlabisMockUser(authorities = Authority.SYSTEM_ADMINISTRATOR)
        @DisplayName("links the scheduled jobs for a system administrator")
        void shouldLinkScheduledJobs() throws Exception {
            mockMvc.perform(get("/api").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.scheduledJobs.href").value(endsWith("/api/scheduled-jobs")));
        }

        @Test
        @WithKlabisMockUser(authorities = Authority.MEMBERS_MANAGE)
        @DisplayName("does not link the scheduled jobs for other users")
        void shouldNotLinkScheduledJobs() throws Exception {
            mockMvc.perform(get("/api").accept(MediaTypes.HAL_FORMS_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$._links.scheduledJobs").doesNotExist());
        }
    }
}

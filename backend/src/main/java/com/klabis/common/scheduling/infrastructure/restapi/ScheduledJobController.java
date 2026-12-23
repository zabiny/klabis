package com.klabis.common.scheduling.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.scheduling.application.JobRun;
import com.klabis.common.scheduling.application.JobSchedule;
import com.klabis.common.scheduling.application.JobState;
import com.klabis.common.scheduling.application.ScheduledJobOverview;
import com.klabis.common.scheduling.application.ScheduledJobsPort;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.ModelWithDomainPostprocessor;
import com.klabis.common.ui.RootModel;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.jspecify.annotations.Nullable;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.klabis.common.ui.HalFormsSupport.klabisAfford;
import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
@PrimaryAdapter
class ScheduledJobController implements ScheduledJobsApi {

    private final ScheduledJobsPort jobs;

    ScheduledJobController(ScheduledJobsPort jobs) {
        this.jobs = jobs;
    }

    @Override
    public ResponseEntity<List<ScheduledJobResponse>> listScheduledJobs() {
        List<ScheduledJobOverview> overviews = jobs.listJobs();
        List<ScheduledJobResponse> response = overviews.stream().map(ScheduledJobController::toResponse).toList();
        HalResponseContext.setDomainList(overviews);
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<ScheduledJobResponse> getScheduledJob(String jobId) {
        ScheduledJobOverview overview = jobs.getJob(jobId);
        HalResponseContext.setDomain(overview);
        return ResponseEntity.ok(toResponse(overview));
    }

    @Override
    public ResponseEntity<Void> runScheduledJob(String jobId) {
        jobs.startByHand(jobId);
        return ResponseEntity.noContent().build();
    }

    private static ScheduledJobResponse toResponse(ScheduledJobOverview job) {
        ScheduledJobResponseBuilder response = ScheduledJobResponseBuilder.builder()
                .id(job.id())
                .state(job.state())
                .nextRunAt(job.nextRunAt())
                .lastRun(toResponse(job.lastRun()));
        switch (job.schedule()) {
            case JobSchedule.Cron cron -> response.cron(cron.expression());
            case JobSchedule.Interval interval -> response.interval(interval.period().toString());
            case null -> {
            }
        }
        return response.build();
    }

    private static @Nullable ScheduledJobLastRun toResponse(@Nullable JobRun run) {
        if (run == null) {
            return null;
        }
        return ScheduledJobLastRunBuilder.builder()
                .startedAt(run.startedAt())
                .duration(run.duration().toString())
                .result(run.result())
                .errorMessage(run.errorMessage())
                .build();
    }
}

@MvcComponent
class ScheduledJobPostprocessor extends ModelWithDomainPostprocessor<ScheduledJobResponse, ScheduledJobOverview> {

    @Override
    public void process(EntityModel<ScheduledJobResponse> model, ScheduledJobOverview job) {
        klabisLinkTo(methodOn(ScheduledJobsApi.class).getScheduledJob(job.id()))
                .map(link -> {
                    Link self = link.withSelfRel();
                    return job.state() == JobState.IDLE
                            ? self.andAffordances(klabisAfford(methodOn(ScheduledJobsApi.class).runScheduledJob(job.id())))
                            : self;
                })
                .ifPresent(model::add);
    }
}

@MvcComponent
class ScheduledJobsRootPostprocessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        klabisLinkTo(methodOn(ScheduledJobsApi.class).listScheduledJobs())
                .ifPresent(link -> model.add(link.withRel("scheduledJobs")));
        return model;
    }
}

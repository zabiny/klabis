package com.klabis.common.timetravel.infrastructure.restapi;

import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.timetravel.application.TimeTravel;
import com.klabis.common.timetravel.application.TimeTravelState;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.RootModel;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Period;

import static com.klabis.common.ui.HalFormsSupport.klabisAfford;
import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@Profile("time-travel")
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
@PrimaryAdapter
class TimeTravelController implements TimeTravelApi {

    private final TimeTravel timeTravel;

    TimeTravelController(TimeTravel timeTravel) {
        this.timeTravel = timeTravel;
    }

    @Override
    public ResponseEntity<TimeTravelResponse> getTimeTravel() {
        return respond(timeTravel.currentState());
    }

    @Override
    public ResponseEntity<TimeTravelResponse> advanceTime() {
        return respond(timeTravel.advanceOneDay());
    }

    @Override
    public ResponseEntity<TimeTravelResponse> resetTime() {
        return respond(timeTravel.reset());
    }

    private static ResponseEntity<TimeTravelResponse> respond(TimeTravelState state) {
        TimeTravelResponse response = TimeTravelResponseBuilder.builder()
                .applicationTime(state.applicationTime())
                .offset(Period.ofDays(state.offset().days()).toString())
                .active(state.offset().isActive())
                .build();
        HalResponseContext.setDomain(response);
        return ResponseEntity.ok(response);
    }
}

/**
 * The self link carries the advanceTime affordance and, while time travels, resetTime; {@code klabisAfford}
 * withholds them from anyone but the system administrator.
 */
@MvcComponent
@Profile("time-travel")
class TimeTravelResponsePostprocessor implements RepresentationModelProcessor<EntityModel<TimeTravelResponse>> {

    @Override
    public EntityModel<TimeTravelResponse> process(EntityModel<TimeTravelResponse> model) {
        klabisLinkTo(methodOn(TimeTravelApi.class).getTimeTravel())
                .map(link -> {
                    Link self = link.withSelfRel().andAffordances(klabisAfford(methodOn(TimeTravelApi.class).advanceTime()));
                    return model.getContent().active()
                            ? self.andAffordances(klabisAfford(methodOn(TimeTravelApi.class).resetTime()))
                            : self;
                })
                .ifPresent(model::add);
        return model;
    }
}

@MvcComponent
@Profile("time-travel")
class TimeTravelRootLinkProcessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        klabisLinkTo(methodOn(TimeTravelApi.class).getTimeTravel())
                .map(link -> link.withRel("timeTravel"))
                .ifPresent(model::add);
        return model;
    }
}

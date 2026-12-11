package com.klabis.events.infrastructure.restapi;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.RootModel;
import com.klabis.common.users.Authority;
import com.klabis.events.application.AttendanceOverviewQuery;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@PrimaryAdapter
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
class AttendanceOverviewController implements AttendanceOverviewApi {

    private final AttendanceOverviewQuery attendanceOverviewQuery;
    private final AttendanceOverviewAccess access;

    AttendanceOverviewController(AttendanceOverviewQuery attendanceOverviewQuery, AttendanceOverviewAccess access) {
        this.attendanceOverviewQuery = attendanceOverviewQuery;
        this.access = access;
    }

    @Override
    public ResponseEntity<List<AttendanceOverviewRowDto>> getAttendanceOverview(Integer year) {
        if (!access.mayOpen()) {
            throw new AccessDeniedException(
                    "Attendance overview requires FINANCE:MANAGE or EVENTS:REGISTER_MEMBER over all members");
        }

        List<AttendanceOverviewQuery.Row> rows = attendanceOverviewQuery.forYear(new AttendanceOverviewQuery.Criteria(year));

        HalResponseContext.setDomainList(rows);
        return ResponseEntity.ok(rows.stream()
                .map(row -> AttendanceOverviewRowDtoBuilder.builder()
                        .memberId(row.memberId().value())
                        .firstName(row.firstName())
                        .lastName(row.lastName())
                        .registrationNumber(row.registrationNumber())
                        .attended(row.attended())
                        .excused(row.excused())
                        .absent(row.absent())
                        .build())
                .toList());
    }
}

/**
 * EVENTS:REGISTER_MEMBER may also be held over specific members (a guardian), which must not open the overview,
 * and the spec cannot declare an authority "over all" for an operation without a member target.
 */
@MvcComponent
class AttendanceOverviewAccess {

    private final AuthorizationEvaluator authorizationEvaluator;

    AttendanceOverviewAccess(AuthorizationEvaluator authorizationEvaluator) {
        this.authorizationEvaluator = authorizationEvaluator;
    }

    boolean mayOpen() {
        return authorizationEvaluator.has(Authority.FINANCE_MANAGE)
                || authorizationEvaluator.has(Authority.EVENTS_REGISTER_MEMBER);
    }
}

@MvcComponent
class AttendanceOverviewRootLinkProcessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    private final AttendanceOverviewAccess access;

    AttendanceOverviewRootLinkProcessor(AttendanceOverviewAccess access) {
        this.access = access;
    }

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        if (access.mayOpen()) {
            model.add(linkTo(methodOn(AttendanceOverviewApi.class).getAttendanceOverview(null))
                    .withRel("attendanceOverview"));
        }
        return model;
    }
}

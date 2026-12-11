package com.klabis.events.infrastructure.restapi;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.RootModel;
import com.klabis.common.users.Authority;
import com.klabis.events.application.EventTypeManagementPort;
import com.klabis.groups.traininggroup.application.TrainingGroupOfMembers;
import com.klabis.events.EventTypeId;
import com.klabis.events.application.AttendanceOverviewQuery;
import com.klabis.groups.traininggroup.TrainingGroupId;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.apache.commons.csv.CSVFormat;
import org.springframework.hateoas.CollectionModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@PrimaryAdapter
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
class AttendanceOverviewController implements AttendanceOverviewApi {

    private final AttendanceOverviewQuery attendanceOverviewQuery;
    private final AttendanceOverviewAccess access;
    private final AttendanceOverviewCsvRenderer csvRenderer;
    private final EventTypeManagementPort eventTypeManagementPort;
    private final TrainingGroupOfMembers trainingGroupOfMembers;

    AttendanceOverviewController(AttendanceOverviewQuery attendanceOverviewQuery, AttendanceOverviewAccess access,
                                 AttendanceOverviewCsvRenderer csvRenderer,
                                 EventTypeManagementPort eventTypeManagementPort,
                                 TrainingGroupOfMembers trainingGroupOfMembers) {
        this.eventTypeManagementPort = eventTypeManagementPort;
        this.trainingGroupOfMembers = trainingGroupOfMembers;
        this.attendanceOverviewQuery = attendanceOverviewQuery;
        this.access = access;
        this.csvRenderer = csvRenderer;
    }

    // Narrows the interface's inherited produces (which lists text/csv for documentation) to the HAL variant,
    // otherwise both methods would claim text/csv and Spring refuses to dispatch (see EventController.getAccommodationList).
    @GetMapping(value = AttendanceOverviewApi.PATH_GET_ATTENDANCE_OVERVIEW,
            produces = {MediaTypes.HAL_FORMS_JSON_VALUE, "application/problem+json"})
    @Override
    public ResponseEntity<List<AttendanceOverviewRowDto>> getAttendanceOverview(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) UUID eventTypeId,
            @RequestParam(required = false) UUID trainingGroupId,
            @RequestParam(required = false) String sort) {
        List<AttendanceOverviewQuery.Row> rows = loadOverview(year, eventTypeId, trainingGroupId, sort).rows();

        HalResponseContext.setDomainList(rows);
        return ResponseEntity.ok(toDtos(rows));
    }

    @GetMapping(value = AttendanceOverviewApi.PATH_GET_ATTENDANCE_OVERVIEW, produces = "text/csv")
    public ResponseEntity<byte[]> getAttendanceOverviewAsCsv(
            @Min(2000) @Max(2100) @RequestParam(required = false) Integer year,
            @RequestParam(required = false) UUID eventTypeId,
            @RequestParam(required = false) UUID trainingGroupId,
            @RequestParam(required = false) String sort) {
        AttendanceOverviewQuery.Result overview = loadOverview(year, eventTypeId, trainingGroupId, sort);
        byte[] csv = csvRenderer.renderToBytes(toDtos(overview.rows()));

        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=\"prehled-ucasti-" + overview.year() + ".csv\"")
                .header("Content-Type", "text/csv; charset=UTF-8")
                .body(csv);
    }

    @Override
    public ResponseEntity<List<AttendanceOverviewOptionDto>> listAttendanceOverviewEventTypeOptions() {
        requireAccess();
        return ResponseEntity.ok(eventTypeManagementPort.listAllSorted().stream()
                .map(type -> option(type.getId().value(), type.getName()))
                .toList());
    }

    @Override
    public ResponseEntity<List<AttendanceOverviewOptionDto>> listAttendanceOverviewTrainingGroupOptions() {
        requireAccess();
        return ResponseEntity.ok(trainingGroupOfMembers.allTrainingGroups().stream()
                .map(group -> option(group.id().value(), group.name()))
                .toList());
    }

    private static AttendanceOverviewOptionDto option(UUID id, String name) {
        return AttendanceOverviewOptionDtoBuilder.builder().value(id.toString()).prompt(name).build();
    }

    private void requireAccess() {
        if (!access.mayOpen()) {
            throw new AccessDeniedException(
                    "Attendance overview requires FINANCE:MANAGE or EVENTS:REGISTER_MEMBER over all members");
        }
    }

    private AttendanceOverviewQuery.Result loadOverview(Integer year, UUID eventTypeId, UUID trainingGroupId, String sort) {
        requireAccess();

        return attendanceOverviewQuery.forYear(new AttendanceOverviewQuery.Criteria(
                year,
                eventTypeId != null ? new EventTypeId(eventTypeId) : null,
                trainingGroupId != null ? new TrainingGroupId(trainingGroupId) : null,
                parseOrder(sort)));
    }

    private static List<AttendanceOverviewRowDto> toDtos(List<AttendanceOverviewQuery.Row> rows) {
        return rows.stream()
                .map(row -> AttendanceOverviewRowDtoBuilder.builder()
                        .memberId(row.memberId().value())
                        .firstName(row.firstName())
                        .lastName(row.lastName())
                        .registrationNumber(row.registrationNumber())
                        .attended(row.attended())
                        .excused(row.excused())
                        .absent(row.absent())
                        .build())
                .toList();
    }

    private static AttendanceOverviewQuery.Order parseOrder(String sort) {
        return SortParam.parse(sort)
                .flatMap(param -> AttendanceOverviewQuery.Column.fromWire(param.field())
                        .map(column -> new AttendanceOverviewQuery.Order(column, param.descending())))
                .orElse(null);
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
            model.add(linkTo(methodOn(AttendanceOverviewApi.class).getAttendanceOverview(null, null, null, null))
                    .withRel("attendanceOverview"));
        }
        return model;
    }
}

@MvcComponent
class AttendanceOverviewCsvRenderer {

    private static final CSVFormat CSV_FORMAT = CsvDocument.format(
            "Příjmení", "Jméno", "Registrační číslo", "Účast", "Omluveno", "Absence");

    byte[] renderToBytes(List<AttendanceOverviewRowDto> rows) {
        return CsvDocument.render(CSV_FORMAT, rows, (row, sink) -> sink.row(
                row.lastName(), row.firstName(), row.registrationNumber(),
                row.attended(), row.excused(), row.absent()));
    }
}

@MvcComponent
class AttendanceOverviewPostprocessor
        implements RepresentationModelProcessor<CollectionModel<EntityModel<AttendanceOverviewRowDto>>> {

    @Override
    public CollectionModel<EntityModel<AttendanceOverviewRowDto>> process(
            CollectionModel<EntityModel<AttendanceOverviewRowDto>> model) {
        klabisLinkTo(methodOn(AttendanceOverviewApi.class).listAttendanceOverviewEventTypeOptions())
                .ifPresent(link -> model.add(link.withRel("eventTypeOptions")));
        klabisLinkTo(methodOn(AttendanceOverviewApi.class).listAttendanceOverviewTrainingGroupOptions())
                .ifPresent(link -> model.add(link.withRel("trainingGroupOptions")));
        return model;
    }
}

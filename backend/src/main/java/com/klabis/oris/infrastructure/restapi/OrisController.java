package com.klabis.oris.infrastructure.restapi;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.OrisEventListFilter;
import com.dpolach.api.orisclient.OrisRegion;
import com.klabis.common.OrisIntegrationComponent;
import com.klabis.oris.OrisEventSummary;
import com.klabis.oris.OrisEventSummaryBuilder;
import com.klabis.oris.OrisImportApi;
import com.klabis.oris.application.ImportedOrisEventsPort;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@OrisIntegrationComponent
@RestController
@PrimaryAdapter
@RequestMapping(produces = MediaType.APPLICATION_JSON_VALUE)
public class OrisController implements OrisImportApi {

    private final OrisApiClient orisApiClient;
    private final ImportedOrisEventsPort importedOrisEventsPort;
    private final Clock clock;

    OrisController(OrisApiClient orisApiClient, ImportedOrisEventsPort importedOrisEventsPort, Clock clock) {
        this.orisApiClient = orisApiClient;
        this.importedOrisEventsPort = importedOrisEventsPort;
        this.clock = clock;
    }

    @Override
    public ResponseEntity<List<OrisEventSummary>> listOrisEvents(List<String> region) {
        List<OrisRegion> regions = (region == null || region.isEmpty())
                ? List.of(OrisRegion.JIHOMORAVSKA)
                : region.stream().map(OrisRegion::valueOf).toList();

        LocalDate today = LocalDate.now(clock);
        List<OrisEventSummary> orisEvents = regions.stream()
                .flatMap(rg -> {
                    OrisEventListFilter filter = OrisEventListFilter.EMPTY
                            .withRegion(rg)
                            .withDateFrom(today)
                            .withDateTo(today.plusYears(1));
                    return orisApiClient.getEventList(filter).payload()
                            .map(eventMap -> eventMap.values().stream())
                            .orElse(Stream.empty());
                })
                .map(e -> OrisEventSummaryBuilder.builder()
                        .id(e.id())
                        .name(e.name())
                        .date(e.date())
                        .location(e.location())
                        .organizer(e.organizer1() != null ? e.organizer1().abbreviation() : null)
                        .build())
                .collect(Collectors.toMap(OrisEventSummary::id, Function.identity(), (a, b) -> a, LinkedHashMap::new))
                .values().stream()
                .toList();

        List<Integer> candidateIds = orisEvents.stream().map(OrisEventSummary::id).toList();
        Set<Integer> alreadyImported = importedOrisEventsPort.findImportedOrisIds(candidateIds);

        List<OrisEventSummary> events = orisEvents.stream()
                .filter(e -> !alreadyImported.contains(e.id()))
                .sorted(Comparator.comparing(OrisEventSummary::date))
                .toList();

        return ResponseEntity.ok(events);
    }
}

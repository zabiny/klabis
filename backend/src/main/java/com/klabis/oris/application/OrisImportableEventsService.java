package com.klabis.oris.application;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.oris.OrisEventSummary;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@OrisIntegrationComponent
class OrisImportableEventsService implements OrisEventImportQuery {

    private static final String DEFAULT_REGION = "JIHOMORAVSKA";

    private final OrisEventCatalog orisEventCatalog;
    private final ImportedOrisEventsPort importedOrisEventsPort;
    private final Clock clock;

    OrisImportableEventsService(OrisEventCatalog orisEventCatalog,
                                ImportedOrisEventsPort importedOrisEventsPort,
                                Clock clock) {
        this.orisEventCatalog = orisEventCatalog;
        this.importedOrisEventsPort = importedOrisEventsPort;
        this.clock = clock;
    }

    @Override
    public List<OrisEventSummary> listImportableEvents(List<String> regions) {
        List<String> effectiveRegions = (regions == null || regions.isEmpty()) ? List.of(DEFAULT_REGION) : regions;

        LocalDate today = LocalDate.now(clock);
        List<OrisEventSummary> orisEvents = orisEventCatalog.listEvents(effectiveRegions, today, today.plusYears(1))
                .stream()
                .collect(Collectors.toMap(OrisEventSummary::id, Function.identity(), (a, b) -> a, LinkedHashMap::new))
                .values().stream()
                .toList();

        List<Integer> candidateIds = orisEvents.stream().map(OrisEventSummary::id).toList();
        Set<Integer> alreadyImported = importedOrisEventsPort.findImportedOrisIds(candidateIds);

        return orisEvents.stream()
                .filter(e -> !alreadyImported.contains(e.id()))
                .sorted(Comparator.comparing(OrisEventSummary::date))
                .toList();
    }
}

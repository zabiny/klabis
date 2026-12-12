package com.klabis.oris.infrastructure.orisapi;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.OrisEventListFilter;
import com.dpolach.api.orisclient.OrisRegion;
import com.klabis.common.OrisIntegrationComponent;
import com.klabis.oris.OrisEventSummary;
import com.klabis.oris.OrisEventSummaryBuilder;
import com.klabis.oris.application.OrisEventCatalog;

import java.time.LocalDate;
import java.util.List;

@OrisIntegrationComponent
class OrisApiEventCatalog implements OrisEventCatalog {

    private final OrisApiClient orisApiClient;

    OrisApiEventCatalog(OrisApiClient orisApiClient) {
        this.orisApiClient = orisApiClient;
    }

    @Override
    public List<OrisEventSummary> listEvents(List<String> regions, LocalDate from, LocalDate to) {
        List<OrisRegion> orisRegions = regions.stream().map(OrisRegion::valueOf).toList();
        return orisRegions.stream()
                .map(region -> OrisEventListFilter.EMPTY.withRegion(region).withDateFrom(from).withDateTo(to))
                .flatMap(filter -> orisApiClient.getEventList(filter).payload().stream())
                .flatMap(eventMap -> eventMap.values().stream())
                .map(e -> OrisEventSummaryBuilder.builder()
                        .id(e.id())
                        .name(e.name())
                        .date(e.date())
                        .location(e.location())
                        .organizer(e.organizer1() != null ? e.organizer1().abbreviation() : null)
                        .build())
                .toList();
    }
}

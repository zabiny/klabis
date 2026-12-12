package com.klabis.oris.application;

import com.klabis.common.ApplicationClock;
import com.klabis.common.FixedApplicationClock;
import com.klabis.oris.OrisEventSummary;
import com.klabis.oris.OrisEventSummaryBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrisImportableEventsService")
@FixedApplicationClock("2026-05-21T10:00:00Z")
class OrisImportableEventsServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 5, 21);

    @Mock
    private OrisEventCatalog orisEventCatalog;

    @Mock
    private ImportedOrisEventsPort importedOrisEventsPort;

    private OrisImportableEventsService service;

    @BeforeEach
    void setUp() {
        service = new OrisImportableEventsService(orisEventCatalog, importedOrisEventsPort, ApplicationClock.asClock());
    }

    @Test
    @DisplayName("should query the default region for the coming year when no region is given")
    void shouldUseDefaultRegionAndYearWindow() {
        when(orisEventCatalog.listEvents(any(), any(), any())).thenReturn(List.of());

        service.listImportableEvents(null);
        service.listImportableEvents(List.of());

        verify(orisEventCatalog, times(2))
                .listEvents(List.of("JIHOMORAVSKA"), TODAY, TODAY.plusYears(1));
    }

    @Test
    @DisplayName("should deduplicate across regions, drop imported events and sort by date")
    void shouldDeduplicateSubtractImportedAndSort() {
        when(orisEventCatalog.listEvents(List.of("PRAHA", "MORAVSKOSLEZSKA"), TODAY, TODAY.plusYears(1)))
                .thenReturn(List.of(event(3, "2026-09-01"), event(1, "2026-07-01"), event(2, "2026-08-01"),
                        event(1, "2026-07-01"), event(4, "2026-06-01")));
        when(importedOrisEventsPort.findImportedOrisIds(List.of(3, 1, 2, 4))).thenReturn(Set.of(2));

        List<OrisEventSummary> result = service.listImportableEvents(List.of("PRAHA", "MORAVSKOSLEZSKA"));

        assertThat(result).extracting(OrisEventSummary::id).containsExactly(4, 1, 3);
    }

    @Test
    @DisplayName("should return nothing when every event is already imported")
    void shouldReturnEmptyWhenAllImported() {
        when(orisEventCatalog.listEvents(List.of("PRAHA"), TODAY, TODAY.plusYears(1)))
                .thenReturn(List.of(event(1, "2026-07-01"), event(2, "2026-08-01")));
        when(importedOrisEventsPort.findImportedOrisIds(List.of(1, 2))).thenReturn(Set.of(1, 2));

        assertThat(service.listImportableEvents(List.of("PRAHA"))).isEmpty();
    }

    @Test
    @DisplayName("should return all events when none is imported yet")
    void shouldReturnAllWhenNoneImported() {
        when(orisEventCatalog.listEvents(List.of("PRAHA"), TODAY, TODAY.plusYears(1)))
                .thenReturn(List.of(event(2, "2026-08-01"), event(1, "2026-07-01")));
        when(importedOrisEventsPort.findImportedOrisIds(List.of(2, 1))).thenReturn(Set.of());

        assertThat(service.listImportableEvents(List.of("PRAHA"))).extracting(OrisEventSummary::id).containsExactly(1, 2);
    }

    private OrisEventSummary event(int id, String date) {
        return OrisEventSummaryBuilder.builder().id(id).name("Race " + id).date(LocalDate.parse(date)).build();
    }
}

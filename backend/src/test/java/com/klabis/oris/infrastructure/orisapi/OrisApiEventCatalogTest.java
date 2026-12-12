package com.klabis.oris.infrastructure.orisapi;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.OrisEventListFilter;
import com.dpolach.api.orisclient.OrisRegion;
import com.dpolach.api.orisclient.dto.EventSummary;
import com.dpolach.api.orisclient.dto.Organizer;
import com.klabis.oris.OrisEventSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrisApiEventCatalog")
class OrisApiEventCatalogTest {

    @Mock
    private OrisApiClient orisApiClient;

    @Test
    @DisplayName("should query the region and date window and map events to summaries")
    void shouldQueryAndMap() {
        Map<String, EventSummary> eventMap = new LinkedHashMap<>();
        eventMap.put("1", new EventSummary(1, "Race", LocalDate.of(2026, 8, 1), "Place",
                new Organizer(1, "OOB", "Orel Brno"), null, null, null, null, null, null));
        eventMap.put("2", new EventSummary(2, "No organizer", LocalDate.of(2026, 8, 2), "Place",
                null, null, null, null, null, null, null));
        when(orisApiClient.getEventList(any())).thenReturn(
                new OrisApiClient.OrisResponse<>(eventMap, "JSON", "OK", null, "getEventList"));
        LocalDate from = LocalDate.of(2026, 5, 21);

        var result = new OrisApiEventCatalog(orisApiClient).listEvents(List.of("JIHOMORAVSKA"), from, from.plusYears(1));

        assertThat(result).extracting(OrisEventSummary::id, OrisEventSummary::organizer)
                .containsExactly(tuple(1, "OOB"), tuple(2, null));
        ArgumentCaptor<OrisEventListFilter> filter = ArgumentCaptor.forClass(OrisEventListFilter.class);
        verify(orisApiClient).getEventList(filter.capture());
        assertThat(filter.getValue()).isEqualTo(OrisEventListFilter.EMPTY
                .withRegion(OrisRegion.JIHOMORAVSKA).withDateFrom(from).withDateTo(from.plusYears(1)));
    }

    @Test
    @DisplayName("should reject an unknown region before calling ORIS for the valid ones")
    void shouldRejectUnknownRegion() {
        assertThatThrownBy(() -> new OrisApiEventCatalog(orisApiClient)
                .listEvents(List.of("PRAHA", "NOWHERE"), LocalDate.now(), LocalDate.now()))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(orisApiClient);
    }
}

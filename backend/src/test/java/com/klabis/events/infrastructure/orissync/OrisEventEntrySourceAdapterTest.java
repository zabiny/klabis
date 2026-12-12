package com.klabis.events.infrastructure.orissync;

import com.dpolach.api.orisclient.autoconfigure.OrisClientProperties;
import com.dpolach.api.orisclient.dto.EventEntryBuilder;
import com.klabis.events.application.sync.OrisEventEntryData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrisEventEntrySourceAdapter")
class OrisEventEntrySourceAdapterTest {

    @Mock
    private OrisEventEntries orisEventEntries;

    private OrisEventEntrySourceAdapter adapter;

    @BeforeEach
    void setUp() {
        OrisClientProperties orisProperties = new OrisClientProperties(true, URI.create("https://oris.example"),
                URI.create("https://oris.example"), ZoneId.of("Europe/Prague"), "yyyy-MM-dd HH:mm:ss", 205);
        adapter = new OrisEventEntrySourceAdapter(orisEventEntries, orisProperties);
    }

    @Test
    @DisplayName("skips entries without a ClubUserID")
    void skipsEntriesWithoutClubUserId() {
        when(orisEventEntries.entriesOf(8123)).thenReturn(List.of(
                EventEntryBuilder.builder().id(1).clubUserId(null).build(),
                EventEntryBuilder.builder().id(2).clubUserId(11).build()));

        assertThat(adapter.clubUserIdsOf(8123)).containsExactly(11);
    }

    @Test
    @DisplayName("evicts the cached entries of the ORIS event")
    void evictsCache() {
        adapter.evict(8123);

        verify(orisEventEntries).evict(8123);
    }

    @Test
    @DisplayName("translates the entry of the club user, converting the ORIS local creation time with the configured timezone")
    void translatesEntry() {
        when(orisEventEntries.entriesOf(8123)).thenReturn(List.of(
                EventEntryBuilder.builder().id(1).clubUserId(999).classId(5).build(),
                EventEntryBuilder.builder().id(2).clubUserId(11).classId(101).si(123456).rentSi(true).note("hello")
                        .createdDateTime(LocalDateTime.of(2026, 3, 1, 12, 0, 0)).build()));

        Optional<OrisEventEntryData> entry = adapter.entryOf(8123, 11);

        assertThat(entry).contains(new OrisEventEntryData("101", 123456, true, "hello",
                Instant.parse("2026-03-01T11:00:00Z")));
    }

    @Test
    @DisplayName("reads a missing RentSI as false and keeps missing class, SI card and creation time empty")
    void translatesMissingValues() {
        when(orisEventEntries.entriesOf(8123)).thenReturn(List.of(
                EventEntryBuilder.builder().id(2).clubUserId(11).rentSi(null).build()));

        assertThat(adapter.entryOf(8123, 11)).contains(new OrisEventEntryData(null, null, false, null, null));
    }

    @Test
    @DisplayName("has no entry when ORIS lists none of that club user")
    void noEntryForOtherClubUser() {
        when(orisEventEntries.entriesOf(8123)).thenReturn(List.of(
                EventEntryBuilder.builder().id(1).clubUserId(999).build(),
                EventEntryBuilder.builder().id(2).clubUserId(null).build()));

        assertThat(adapter.entryOf(8123, 11)).isEmpty();
    }
}

package com.klabis.events.infrastructure.orissync;

import com.dpolach.api.orisclient.dto.EventEntryBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrisEventEntrySourceAdapter")
class OrisEventEntrySourceAdapterTest {

    @Mock
    private OrisEventEntries orisEventEntries;

    @Test
    @DisplayName("skips entries without a ClubUserID")
    void skipsEntriesWithoutClubUserId() {
        when(orisEventEntries.entriesOf(8123)).thenReturn(List.of(
                EventEntryBuilder.builder().id(1).clubUserId(null).build(),
                EventEntryBuilder.builder().id(2).clubUserId(11).build()));

        assertThat(new OrisEventEntrySourceAdapter(orisEventEntries).clubUserIdsOf(8123)).containsExactly(11);
    }

    @Test
    @DisplayName("evicts the cached entries of the ORIS event")
    void evictsCache() {
        new OrisEventEntrySourceAdapter(orisEventEntries).evict(8123);

        verify(orisEventEntries).evict(8123);
    }
}

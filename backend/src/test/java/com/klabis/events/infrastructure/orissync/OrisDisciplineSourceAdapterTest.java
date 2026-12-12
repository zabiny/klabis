package com.klabis.events.infrastructure.orissync;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.dto.lov.DisciplineListEntry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrisDisciplineSourceAdapter")
class OrisDisciplineSourceAdapterTest {

    @Mock
    private OrisApiClient orisApiClient;

    @Test
    @DisplayName("lists the ids of the disciplines ORIS reports")
    void listsDisciplineIds() {
        Map<String, DisciplineListEntry> byId = new LinkedHashMap<>();
        for (String id : List.of("1", "2")) {
            DisciplineListEntry entry = Mockito.mock(DisciplineListEntry.class);
            Mockito.when(entry.id()).thenReturn(id);
            byId.put(id, entry);
        }
        Mockito.doReturn(new OrisApiClient.OrisResponse<>(byId, "JSON", "OK", null, "listDisciplines"))
                .when(orisApiClient).listDisciplines();

        assertThat(new OrisDisciplineSourceAdapter(orisApiClient).listDisciplineIds()).containsExactly("1", "2");
    }

    @Test
    @DisplayName("is empty when ORIS reports no disciplines")
    void emptyWhenNoDisciplines() {
        Mockito.doReturn(new OrisApiClient.OrisResponse<>(Map.of(), "JSON", "OK", null, "listDisciplines"))
                .when(orisApiClient).listDisciplines();

        assertThat(new OrisDisciplineSourceAdapter(orisApiClient).listDisciplineIds()).isEmpty();
    }
}

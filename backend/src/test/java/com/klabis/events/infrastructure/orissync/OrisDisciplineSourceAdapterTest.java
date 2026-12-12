package com.klabis.events.infrastructure.orissync;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.dto.lov.DisciplineListEntry;
import com.klabis.events.application.sync.DisciplineProjection;
import com.klabis.events.domain.DisciplineNotFoundException;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrisDisciplineSourceAdapter")
class OrisDisciplineSourceAdapterTest {

    @Mock
    private OrisApiClient orisApiClient;

    @Test
    @DisplayName("lists the ids of the disciplines ORIS reports")
    void listsDisciplineIds() {
        stubOrisDisciplines(orisEntry("1", "OB", "Orientační běh"), orisEntry("2", "SP", "Sprint"));

        assertThat(new OrisDisciplineSourceAdapter(orisApiClient).listDisciplineIds()).containsExactly("1", "2");
    }

    @Test
    @DisplayName("is empty when ORIS reports no disciplines")
    void emptyWhenNoDisciplines() {
        Mockito.doReturn(new OrisApiClient.OrisResponse<>(Map.of(), "JSON", "OK", null, "listDisciplines"))
                .when(orisApiClient).listDisciplines();

        assertThat(new OrisDisciplineSourceAdapter(orisApiClient).listDisciplineIds()).isEmpty();
    }

    @Test
    @DisplayName("read maps name to code and descriptionCZ to name")
    void readMapsNameAndDescription() {
        stubOrisDisciplines(orisEntry("42", "OB", "Orientační běh"));

        DisciplineProjection projection = new OrisDisciplineSourceAdapter(orisApiClient).read("42");

        assertThat(projection).isEqualTo(new DisciplineProjection("OB", "Orientační běh"));
    }

    @Test
    @DisplayName("read falls back to name when ORIS sends no descriptionCZ")
    void readFallsBackToNameWhenDescriptionMissing() {
        stubOrisDisciplines(orisEntry("42", "OB", null));

        assertThat(new OrisDisciplineSourceAdapter(orisApiClient).read("42"))
                .isEqualTo(new DisciplineProjection("OB", "OB"));
    }

    @Test
    @DisplayName("read falls back to name when ORIS sends a blank descriptionCZ")
    void readFallsBackToNameWhenDescriptionBlank() {
        stubOrisDisciplines(orisEntry("42", "OB", "   "));

        assertThat(new OrisDisciplineSourceAdapter(orisApiClient).read("42"))
                .isEqualTo(new DisciplineProjection("OB", "OB"));
    }

    @Test
    @DisplayName("read throws DisciplineNotFoundException when no ORIS entry matches the external id")
    void readThrowsWhenNoEntryMatches() {
        stubOrisDisciplines(orisEntry("99", "SP", "Sprint"));

        assertThatThrownBy(() -> new OrisDisciplineSourceAdapter(orisApiClient).read("42"))
                .isInstanceOf(DisciplineNotFoundException.class);
    }

    private static DisciplineListEntry orisEntry(String id, String name, String descriptionCZ) {
        DisciplineListEntry entry = Mockito.mock(DisciplineListEntry.class);
        Mockito.lenient().when(entry.id()).thenReturn(id);
        Mockito.lenient().when(entry.name()).thenReturn(name);
        Mockito.lenient().when(entry.descriptionCZ()).thenReturn(descriptionCZ);
        return entry;
    }

    private void stubOrisDisciplines(DisciplineListEntry... entries) {
        Map<String, DisciplineListEntry> byId = new LinkedHashMap<>();
        for (DisciplineListEntry entry : entries) {
            byId.put(entry.id(), entry);
        }
        Mockito.doReturn(new OrisApiClient.OrisResponse<>(byId, "JSON", "OK", null, "listDisciplines"))
                .when(orisApiClient).listDisciplines();
    }
}

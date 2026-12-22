package com.klabis.events.infrastructure.orissync;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.dto.lov.LevelListEntry;
import com.klabis.events.domain.EventRanking;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrisRankingLevelSourceAdapter")
class OrisRankingLevelSourceAdapterTest {

    @Mock
    private OrisApiClient orisApiClient;

    @Test
    @DisplayName("maps the level id, short name and Czech name of the ORIS levels")
    void mapsLevels() {
        stubLevels(level("3", "ŽB", "Žebříček B"), level("4", "OŽ", "Oblastní žebříček"));

        assertThat(adapter().listLevels()).containsExactly(
                EventRanking.of(3, "ŽB", "Žebříček B"),
                EventRanking.of(4, "OŽ", "Oblastní žebříček"));
    }

    @Test
    @DisplayName("names a level by its short name when ORIS sends no Czech name")
    void fallsBackToShortName() {
        stubLevels(level("6", "OST", null));

        assertThat(adapter().listLevels()).containsExactly(EventRanking.of(6, "OST", "OST"));
    }

    @Test
    @DisplayName("is empty when ORIS is switched off")
    void emptyWithoutOris() {
        assertThat(new OrisRankingLevelSourceAdapter(Optional.empty()).listLevels()).isEmpty();
    }

    @Test
    @DisplayName("is empty when the ORIS call fails")
    void emptyWhenOrisFails() {
        Mockito.when(orisApiClient.listLevels()).thenThrow(new IllegalStateException("oris unavailable"));

        assertThat(adapter().listLevels()).isEmpty();
    }

    private OrisRankingLevelSourceAdapter adapter() {
        return new OrisRankingLevelSourceAdapter(Optional.of(orisApiClient));
    }

    private void stubLevels(LevelListEntry... entries) {
        Map<String, LevelListEntry> levels = new LinkedHashMap<>();
        for (LevelListEntry entry : entries) {
            levels.put("Level_" + entry.id(), entry);
        }
        Mockito.doReturn(new OrisApiClient.OrisResponse<>(levels, "JSON", "OK", null, "getList"))
                .when(orisApiClient).listLevels();
    }

    private static LevelListEntry level(String id, String shortName, String czechName) {
        return new LevelListEntry(id, shortName, czechName, null, null);
    }
}

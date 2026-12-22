package com.klabis.membershipfees.infrastructure;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.dto.lov.LevelListEntry;
import com.klabis.common.ui.HalFormsInlineOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrisRankingOptionsAdapter")
class OrisRankingOptionsAdapterTest {

    @Mock
    private OrisApiClient orisApiClient;

    @Test
    @DisplayName("offers the level's short name as value and its Czech name as prompt")
    void offersShortNameAsValue() {
        Mockito.doReturn(new OrisApiClient.OrisResponse<>(
                        Map.of("Level_3", new LevelListEntry("3", "ŽB", "Žebříček B", null, null)),
                        "JSON", "OK", null, "getList"))
                .when(orisApiClient).listLevels();

        assertThat(new OrisRankingOptionsAdapter(Optional.of(orisApiClient)).listRankingOptions())
                .containsExactly(new HalFormsInlineOption("ŽB", "Žebříček B"));
    }
}

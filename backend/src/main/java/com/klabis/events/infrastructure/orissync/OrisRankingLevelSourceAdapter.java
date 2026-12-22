package com.klabis.events.infrastructure.orissync;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.dto.lov.LevelListEntry;
import com.klabis.events.application.RankingLevelSource;
import com.klabis.events.domain.EventRanking;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * A plain component with an optional client rather than an {@code @OrisIntegrationComponent}: without ORIS the
 * events module still offers the (then empty) choice.
 */
@Component
@SecondaryAdapter
class OrisRankingLevelSourceAdapter implements RankingLevelSource {

    private static final Logger log = LoggerFactory.getLogger(OrisRankingLevelSourceAdapter.class);

    private final Optional<OrisApiClient> orisApiClient;

    OrisRankingLevelSourceAdapter(Optional<OrisApiClient> orisApiClient) {
        this.orisApiClient = orisApiClient;
    }

    @Override
    public List<EventRanking> listLevels() {
        if (orisApiClient.isEmpty()) {
            return List.of();
        }
        try {
            return orisApiClient.get().listLevels().payload()
                    .map(levels -> levels.values().stream()
                            .map(OrisRankingLevelSourceAdapter::toRanking)
                            .toList())
                    .orElseGet(List::of);
        } catch (RuntimeException e) {
            log.warn("ORIS level list unavailable, offering no rankings", e);
            return List.of();
        }
    }

    private static EventRanking toRanking(LevelListEntry level) {
        String name = level.descriptionCZ() != null && !level.descriptionCZ().isBlank()
                ? level.descriptionCZ()
                : level.name();
        return EventRanking.of(Integer.parseInt(level.id()), level.name(), name);
    }
}

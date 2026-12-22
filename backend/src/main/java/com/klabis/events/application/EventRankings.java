package com.klabis.events.application;

import com.klabis.events.domain.EventRanking;
import com.klabis.events.domain.RankingNotVerifiedException;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * The ranking levels an event can be given.
 */
@Component
public class EventRankings {

    private final RankingLevelSource rankingLevelSource;

    EventRankings(RankingLevelSource rankingLevelSource) {
        this.rankingLevelSource = rankingLevelSource;
    }

    /**
     * Empty when ORIS is switched off or cannot be read.
     */
    public List<EventRanking> list() {
        return rankingLevelSource.listLevels();
    }

    /**
     * The ranking of the chosen short name. The event's current ranking is kept without reading ORIS, so that an
     * edit which leaves the ranking as it is does not depend on ORIS.
     *
     * @throws RankingNotVerifiedException when the short name cannot be found among the ORIS levels
     */
    public EventRanking rankingFor(String shortName, @Nullable EventRanking current) {
        if (current != null && current.shortName().equals(shortName)) {
            return current;
        }
        return rankingLevelSource.listLevels().stream()
                .filter(level -> level.shortName().equals(shortName))
                .findFirst()
                .orElseThrow(() -> new RankingNotVerifiedException(shortName));
    }
}

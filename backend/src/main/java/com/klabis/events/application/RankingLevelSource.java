package com.klabis.events.application;

import com.klabis.events.domain.EventRanking;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;

@SecondaryPort
public interface RankingLevelSource {

    /**
     * The ranking levels ORIS lists, or an empty list when ORIS is switched off or cannot be read.
     */
    List<EventRanking> listLevels();
}

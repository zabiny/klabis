package com.klabis.events.application;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;

@SecondaryPort
public interface OrisEventEntrySource {

    /**
     * @return ClubUserIDs of the club's ORIS entries of the event, entries without a ClubUserID left out
     */
    List<Integer> clubUserIdsOf(int orisEventId);

    void evict(int orisEventId);
}

package com.klabis.events.application.sync;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;
import java.util.Optional;

@SecondaryPort
public interface OrisEventEntrySource {

    /**
     * @return ClubUserIDs of the club's ORIS entries of the event, entries without a ClubUserID left out
     */
    List<Integer> clubUserIdsOf(int orisEventId);

    /**
     * @return the club's ORIS entry of the member in the event, empty when the member has none
     * @throws IllegalStateException when ORIS cannot be asked for the entries
     */
    Optional<OrisEventEntryData> entryOf(int orisEventId, int clubUserId);

    void evict(int orisEventId);
}

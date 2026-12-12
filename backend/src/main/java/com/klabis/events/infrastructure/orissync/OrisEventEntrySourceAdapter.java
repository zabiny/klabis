package com.klabis.events.infrastructure.orissync;

import com.dpolach.api.orisclient.dto.EventEntry;
import com.klabis.common.OrisIntegrationComponent;
import com.klabis.events.application.OrisEventEntrySource;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;

import java.util.List;
import java.util.Objects;

@OrisIntegrationComponent
@SecondaryAdapter
class OrisEventEntrySourceAdapter implements OrisEventEntrySource {

    private final OrisEventEntries orisEventEntries;

    OrisEventEntrySourceAdapter(OrisEventEntries orisEventEntries) {
        this.orisEventEntries = orisEventEntries;
    }

    @Override
    public List<Integer> clubUserIdsOf(int orisEventId) {
        return orisEventEntries.entriesOf(orisEventId).stream()
                .map(EventEntry::clubUserId)
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    public void evict(int orisEventId) {
        orisEventEntries.evict(orisEventId);
    }
}

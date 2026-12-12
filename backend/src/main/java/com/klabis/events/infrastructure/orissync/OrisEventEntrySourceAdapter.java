package com.klabis.events.infrastructure.orissync;

import com.dpolach.api.orisclient.autoconfigure.OrisClientProperties;
import com.dpolach.api.orisclient.dto.EventEntry;
import com.klabis.common.OrisIntegrationComponent;
import com.klabis.events.application.sync.OrisEventEntryData;
import com.klabis.events.application.sync.OrisEventEntrySource;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

@OrisIntegrationComponent
@SecondaryAdapter
class OrisEventEntrySourceAdapter implements OrisEventEntrySource {

    private final OrisEventEntries orisEventEntries;
    private final OrisClientProperties orisClientProperties;

    OrisEventEntrySourceAdapter(OrisEventEntries orisEventEntries, OrisClientProperties orisClientProperties) {
        this.orisEventEntries = orisEventEntries;
        this.orisClientProperties = orisClientProperties;
    }

    @Override
    public List<Integer> clubUserIdsOf(int orisEventId) {
        return orisEventEntries.entriesOf(orisEventId).stream()
                .map(EventEntry::clubUserId)
                .filter(Objects::nonNull)
                .toList();
    }

    @Override
    public Optional<OrisEventEntryData> entryOf(int orisEventId, int clubUserId) {
        return orisEventEntries.entriesOf(orisEventId).stream()
                .filter(entry -> entry.clubUserId() != null && entry.clubUserId() == clubUserId)
                .findFirst()
                .map(this::toData);
    }

    @Override
    public void evict(int orisEventId) {
        orisEventEntries.evict(orisEventId);
    }

    private OrisEventEntryData toData(EventEntry entry) {
        return new OrisEventEntryData(
                entry.classId() != null ? String.valueOf(entry.classId()) : null,
                entry.si(),
                Boolean.TRUE.equals(entry.rentSi()),
                entry.note(),
                entry.createdDateTime() != null
                        ? entry.createdDateTime().atZone(orisClientProperties.timezone()).toInstant() : null);
    }
}

package com.klabis.events.infrastructure.orissync;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.dto.lov.DisciplineListEntry;
import com.klabis.common.OrisIntegrationComponent;
import com.klabis.events.application.sync.DisciplineProjection;
import com.klabis.events.application.sync.OrisDisciplineSource;
import com.klabis.events.domain.DisciplineNotFoundException;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;

import java.util.List;

/**
 * ORIS has no get-one-discipline endpoint, so {@link #read} picks the matching entry out of the full list.
 * {@code DisciplineListEntry.name()} is ORIS's short technical designation (e.g. {@code "OB"}) and
 * {@code descriptionCZ()} the Czech name; the name falls back to the designation when no description is sent.
 */
@OrisIntegrationComponent
@SecondaryAdapter
class OrisDisciplineSourceAdapter implements OrisDisciplineSource {

    private final OrisApiClient orisApiClient;

    OrisDisciplineSourceAdapter(OrisApiClient orisApiClient) {
        this.orisApiClient = orisApiClient;
    }

    @Override
    public List<String> listDisciplineIds() {
        return orisApiClient.listDisciplines().payload()
                .map(disciplines -> disciplines.values().stream().map(DisciplineListEntry::id).toList())
                .orElseGet(List::of);
    }

    @Override
    public DisciplineProjection read(String externalId) {
        DisciplineListEntry entry = orisApiClient.listDisciplines().payload()
                .flatMap(disciplines -> disciplines.values().stream()
                        .filter(candidate -> externalId.equals(candidate.id()))
                        .findFirst())
                .orElseThrow(() -> new DisciplineNotFoundException(externalId));
        return toProjection(entry);
    }

    private static DisciplineProjection toProjection(DisciplineListEntry entry) {
        String name = (entry.descriptionCZ() != null && !entry.descriptionCZ().isBlank())
                ? entry.descriptionCZ()
                : entry.name();
        return new DisciplineProjection(entry.name(), name);
    }
}

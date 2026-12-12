package com.klabis.events.infrastructure.orissync;

import com.dpolach.api.orisclient.OrisApiClient;
import com.dpolach.api.orisclient.dto.lov.DisciplineListEntry;
import com.klabis.common.OrisIntegrationComponent;
import com.klabis.events.application.OrisDisciplineSource;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;

import java.util.List;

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
}

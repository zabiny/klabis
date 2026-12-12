package com.klabis.events.application.sync;

import com.klabis.events.domain.DisciplineNotFoundException;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;

@SecondaryPort
public interface OrisDisciplineSource {

    /**
     * @return ORIS ids of every discipline ORIS lists, empty when ORIS reports none
     */
    List<String> listDisciplineIds();

    /**
     * @throws DisciplineNotFoundException when ORIS lists no discipline with the given id
     */
    DisciplineProjection read(String externalId);
}

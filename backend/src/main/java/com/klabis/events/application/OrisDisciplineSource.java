package com.klabis.events.application;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;

@SecondaryPort
public interface OrisDisciplineSource {

    /**
     * @return ORIS ids of every discipline ORIS lists, empty when ORIS reports none
     */
    List<String> listDisciplineIds();
}

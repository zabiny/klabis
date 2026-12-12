package com.klabis.events.application;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface DisciplineDiscoveryPort {

    /**
     * Enrols for synchronisation every ORIS discipline Klabis has never paired yet.
     */
    void discoverNewDisciplines();
}

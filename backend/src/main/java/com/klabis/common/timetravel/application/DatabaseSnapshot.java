package com.klabis.common.timetravel.application;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

@SecondaryPort
public interface DatabaseSnapshot {

    void createSnapshot();

    /**
     * Returns the data to the state kept by {@link #createSnapshot()}, keeping current sign-ins.
     *
     * @return {@code false} when no snapshot existed and the data were left untouched
     */
    boolean restoreSnapshot();
}

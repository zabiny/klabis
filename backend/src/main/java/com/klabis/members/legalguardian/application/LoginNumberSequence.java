package com.klabis.members.legalguardian.application;

import org.jmolecules.architecture.hexagonal.SecondaryPort;

@SecondaryPort
public interface LoginNumberSequence {

    /**
     * Next number of the series of non-member legal guardian login names: 1, 2, ... Numbers are never reused.
     */
    long next();
}

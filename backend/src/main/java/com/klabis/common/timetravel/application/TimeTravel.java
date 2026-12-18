package com.klabis.common.timetravel.application;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

@PrimaryPort
public interface TimeTravel {

    TimeTravelState currentState();

    TimeTravelState advanceOneDay();

    TimeTravelState reset();
}

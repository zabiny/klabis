package com.klabis.oris.application;

import com.klabis.oris.OrisEventSummary;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

@PrimaryPort
public interface OrisEventImportQuery {

    /**
     * Lists ORIS events in the coming year that the club has not imported yet, ordered by date.
     *
     * @param regions ORIS region names; null or empty selects the club's default region
     */
    List<OrisEventSummary> listImportableEvents(List<String> regions);
}

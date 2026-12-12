package com.klabis.oris.application;

import com.klabis.oris.OrisEventSummary;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.time.LocalDate;
import java.util.List;

@SecondaryPort
public interface OrisEventCatalog {

    /**
     * @param regions ORIS region names; an unknown name fails with {@link IllegalArgumentException} before any ORIS call
     */
    List<OrisEventSummary> listEvents(List<String> regions, LocalDate from, LocalDate to);
}

package com.klabis.groups.freegroup.domain;

import org.jmolecules.architecture.hexagonal.SecondaryPort;
import com.klabis.groups.freegroup.FreeGroupId;

import java.util.List;
import java.util.Optional;

@SecondaryPort
public interface FreeGroupRepository {

    FreeGroup save(FreeGroup group);

    Optional<FreeGroup> findById(FreeGroupId id);

    List<FreeGroup> findAll(FreeGroupFilter filter);

    Optional<FreeGroup> findOne(FreeGroupFilter filter);

    boolean exists(FreeGroupFilter filter);

    boolean existsById(FreeGroupId id);

    /**
     * Publishes the events registered on the aggregate before removing it, because the plain DELETE
     * bypasses the event publication that {@link #save} gets from the persistence layer.
     */
    void delete(FreeGroup group);
}

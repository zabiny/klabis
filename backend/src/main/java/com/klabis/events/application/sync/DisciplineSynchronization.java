package com.klabis.events.application.sync;

import com.klabis.common.OrisIntegrationComponent;
import com.klabis.events.DisciplineId;
import com.klabis.events.domain.Discipline;
import com.klabis.events.domain.DisciplineNotFoundException;
import com.klabis.events.domain.DisciplineRepository;
import com.klabis.sync.domain.ExternalSystem;
import com.klabis.sync.domain.ExternalVersionToken;
import com.klabis.sync.domain.SyncCapabilities;
import com.klabis.sync.domain.SyncEntityType;
import com.klabis.sync.domain.SyncProjection;
import com.klabis.sync.domain.SynchronizationAdapter;
import org.jmolecules.architecture.hexagonal.Application;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * The ORIS discipline {@link SynchronizationAdapter}: pull-only,
 * creating the local side but never writing outward — ORIS is the sole owner of a
 * discipline's {@code code}/{@code name} once paired.
 * <p>
 * Owns the local side through {@link DisciplineRepository}; the ORIS side is delegated to
 * {@link OrisDisciplineSource}.
 */
@OrisIntegrationComponent
@Application
class DisciplineSynchronization implements SynchronizationAdapter {

    private static final SyncCapabilities CAPABILITIES = SyncCapabilities.pullOnlyCreating();

    private final DisciplineRepository disciplineRepository;
    private final OrisDisciplineSource orisDisciplineSource;

    DisciplineSynchronization(DisciplineRepository disciplineRepository, OrisDisciplineSource orisDisciplineSource) {
        this.disciplineRepository = disciplineRepository;
        this.orisDisciplineSource = orisDisciplineSource;
    }

    @Override
    public SyncEntityType entityType() {
        return SyncEntityType.DISCIPLINE;
    }

    @Override
    public ExternalSystem system() {
        return ExternalSystem.ORIS;
    }

    @Override
    public SyncCapabilities capabilities() {
        return CAPABILITIES;
    }

    @Override
    public Class<? extends SyncProjection> projectionType() {
        return DisciplineProjection.class;
    }

    @Override
    public SyncProjection readLocal(String entityId) {
        Discipline discipline = findDiscipline(toDisciplineId(entityId));
        return new DisciplineProjection(discipline.getCode(), discipline.getName());
    }

    @Override
    public SyncProjection readExternal(String externalId) {
        return orisDisciplineSource.read(externalId);
    }

    /**
     * Always empty: {@code oris-client} offers no cheap per-discipline or per-list
     * version signal — {@code listDisciplines()} carries no version field. The engine
     * falls back to a full read on every pass, as it does for any adapter without a token.
     */
    @Override
    public Optional<ExternalVersionToken> externalVersion(String externalId) {
        return Optional.empty();
    }

    @Override
    @Transactional
    public void applyToLocal(String entityId, SyncProjection projection) {
        DisciplineId disciplineId = toDisciplineId(entityId);
        DisciplineProjection disciplineProjection = (DisciplineProjection) projection;

        Discipline discipline = findDiscipline(disciplineId);
        discipline.update(disciplineProjection.code(), disciplineProjection.name());

        disciplineRepository.save(discipline);
    }

    @Override
    @Transactional
    public String createLocal(SyncProjection projection) {
        DisciplineProjection disciplineProjection = (DisciplineProjection) projection;

        Discipline discipline = Discipline.create(
                new Discipline.CreateDiscipline(disciplineProjection.code(), disciplineProjection.name()));

        Discipline saved = disciplineRepository.save(discipline);
        return saved.getId().value().toString();
    }

    @Override
    public void applyToExternal(String externalId, SyncProjection projection) {
        throw new UnsupportedOperationException(
                "The ORIS discipline adapter declares no outward write capability");
    }

    private Discipline findDiscipline(DisciplineId disciplineId) {
        return disciplineRepository.findById(disciplineId)
                .orElseThrow(() -> new DisciplineNotFoundException(disciplineId));
    }

    private static DisciplineId toDisciplineId(String entityId) {
        return new DisciplineId(UUID.fromString(entityId));
    }
}

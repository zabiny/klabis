package com.klabis.sync.application;

import com.klabis.sync.SyncRecordId;
import com.klabis.sync.domain.SyncStatus;
import com.klabis.sync.domain.SyncTarget;
import org.jmolecules.architecture.hexagonal.SecondaryPort;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Read side of the synchronisation history. The reads join attempts with their record and filter in
 * SQL, so they cannot be expressed through the repositories. Attempt views come without
 * {@link AttemptView#performedBy()}; {@link SyncHistoryQuery} resolves it.
 */
@SecondaryPort
public interface SyncHistoryReader {

    /**
     * Newest first. The sort of {@code pageable} is ignored.
     */
    Page<AttemptView> findAttempts(AttemptFilter filter, Pageable pageable);

    /**
     * Attempts of one record, newest first, applying the same "changed nothing" rule as {@link #findAttempts}.
     * The sort of {@code pageable} is ignored.
     */
    Page<AttemptView> findAttemptsOf(SyncRecordId recordId, boolean includeUnchanged, Pageable pageable);

    /**
     * Records currently in any of {@code statuses}, ordered by entity type and id.
     */
    List<RecordRow> findRecordsIn(Set<SyncStatus> statuses);

    /**
     * A record's current state without the failed-attempt count, which is derived from its attempts.
     */
    record RecordRow(SyncRecordId id, SyncTarget target, String externalId, SyncStatus status,
                     @Nullable Instant lastSuccessfulSyncAt) {
    }
}

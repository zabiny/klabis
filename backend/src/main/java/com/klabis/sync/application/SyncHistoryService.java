package com.klabis.sync.application;

import com.klabis.common.users.UserId;
import com.klabis.common.users.UserService;
import com.klabis.common.users.domain.User;
import com.klabis.sync.SyncRecordId;
import com.klabis.sync.domain.SyncAttemptRepository;
import com.klabis.sync.domain.SyncAttempts;
import com.klabis.sync.domain.SyncStatus;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
class SyncHistoryService implements SyncHistoryQuery {

    private final SyncHistoryReader reader;
    private final SyncAttemptRepository attemptRepository;
    private final UserService userService;

    SyncHistoryService(SyncHistoryReader reader, SyncAttemptRepository attemptRepository, UserService userService) {
        this.reader = reader;
        this.attemptRepository = attemptRepository;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    @Override
    public Page<AttemptView> listAttempts(AttemptFilter filter, Pageable pageable) {
        return reader.findAttempts(filter, pageable).map(this::withPerformedBy);
    }

    @Transactional(readOnly = true)
    @Override
    public Page<AttemptView> listAttemptsOf(SyncRecordId recordId, boolean includeUnchanged, Pageable pageable) {
        return reader.findAttemptsOf(recordId, includeUnchanged, pageable).map(this::withPerformedBy);
    }

    @Transactional(readOnly = true)
    @Override
    public List<RecordView> listRecordsIn(Set<SyncStatus> statuses) {
        if (statuses.isEmpty()) {
            return List.of();
        }
        return reader.findRecordsIn(statuses).stream().map(this::toRecordView).toList();
    }

    private RecordView toRecordView(SyncHistoryReader.RecordRow row) {
        int failed = SyncAttempts.failedSinceLastSuccess(attemptRepository.findByRecordIdOrderByStartedAtDesc(row.id()));
        return new RecordView(row.target(), row.externalId(), row.status(), row.lastSuccessfulSyncAt(), failed);
    }

    private AttemptView withPerformedBy(AttemptView view) {
        return view.withPerformedBy(performedBy(view.attempt().getActingUser()));
    }

    private String performedBy(String actingUser) {
        if (actingUser == null) {
            return null;
        }
        UUID userUuid;
        try {
            userUuid = UUID.fromString(actingUser);
        } catch (IllegalArgumentException e) {
            return null;
        }
        return userService.findUserById(new UserId(userUuid))
                .map(User::getUsername)
                .orElse(null);
    }
}

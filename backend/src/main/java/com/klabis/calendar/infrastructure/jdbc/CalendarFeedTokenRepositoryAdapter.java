package com.klabis.calendar.infrastructure.jdbc;

import com.klabis.calendar.domain.CalendarFeedToken;
import com.klabis.calendar.domain.CalendarFeedTokenRepository;
import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.common.users.UserId;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@SecondaryAdapter
@Repository
class CalendarFeedTokenRepositoryAdapter implements CalendarFeedTokenRepository {

    private final CalendarFeedTokenJdbcRepository jdbcRepository;

    private final ConcurrencyConflicts conflicts;

    CalendarFeedTokenRepositoryAdapter(CalendarFeedTokenJdbcRepository jdbcRepository, ConcurrencyConflicts conflicts) {
        this.jdbcRepository = jdbcRepository;
        this.conflicts = conflicts;
    }

    @Override
    public CalendarFeedToken save(CalendarFeedToken token) {
        try {
            return jdbcRepository.save(CalendarFeedTokenMemento.from(token)).toDomain();
        } catch (DuplicateKeyException e) {
            // Two first tokens of one user generated at once: there is no version to compare yet
            conflicts.sameMoment(CalendarFeedTokenMemento.class, token.getUserId().uuid(), null);
            throw new OptimisticLockingFailureException("Calendar feed token was generated at the same moment", e);
        }
    }

    @Override
    public Optional<CalendarFeedToken> findByUserId(UserId userId) {
        return jdbcRepository.findById(userId.uuid()).map(CalendarFeedTokenMemento::toDomain);
    }

    @Override
    public List<CalendarFeedToken> findByTokenLookup(String tokenLookup) {
        return jdbcRepository.findByTokenLookup(tokenLookup).stream()
                .map(CalendarFeedTokenMemento::toDomain)
                .toList();
    }
}

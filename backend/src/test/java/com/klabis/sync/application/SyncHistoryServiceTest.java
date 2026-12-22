package com.klabis.sync.application;

import com.klabis.common.users.UserId;
import com.klabis.common.users.UserService;
import com.klabis.common.users.domain.User;
import com.klabis.sync.SyncRecordId;
import com.klabis.sync.application.SyncHistoryReader.RecordRow;
import com.klabis.sync.domain.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SyncHistoryService")
class SyncHistoryServiceTest {

    private static final Instant BASE = Instant.parse("2026-01-01T10:00:00Z");
    private static final Pageable PAGE = PageRequest.of(0, 10);

    @Mock
    private SyncHistoryReader reader;

    @Mock
    private SyncAttemptRepository attemptRepository;

    @Mock
    private UserService userService;

    private SyncHistoryService service() {
        return new SyncHistoryService(reader, attemptRepository, userService);
    }

    private static SyncAttempt attempt(int minutes, SyncDirection direction, SyncOutcome outcome, String actingUser) {
        return SyncAttempt.record(SyncRecordId.newId(), BASE.plusSeconds(minutes * 60L), SyncTriggerKind.SCHEDULED,
                direction, outcome, SyncHash.of("h"), SyncHash.of("h"), null, actingUser);
    }

    private static AttemptView viewOf(String actingUser) {
        return new AttemptView(attempt(1, SyncDirection.INWARD, SyncOutcome.SUCCESS, actingUser),
                new SyncTarget(SyncEntityType.EVENT, "event-1"), "8123", null);
    }

    private static Page<AttemptView> pageOf(AttemptView... views) {
        return new PageImpl<>(List.of(views), PAGE, views.length);
    }

    @Test
    @DisplayName("listAttempts() resolves the acting user's username")
    void resolvesUsername() {
        UserId actingUser = UserId.newId();
        when(reader.findAttempts(any(), any())).thenReturn(pageOf(viewOf(actingUser.uuid().toString())));
        when(userService.findUserById(actingUser)).thenReturn(Optional.of(User.createdUser("ZBM9000")));

        Page<AttemptView> page = service().listAttempts(AttemptFilter.all(), PAGE);

        assertThat(page.getContent()).singleElement().satisfies(view -> {
            assertThat(view.performedBy()).isEqualTo("ZBM9000");
            assertThat(view.target()).isEqualTo(new SyncTarget(SyncEntityType.EVENT, "event-1"));
            assertThat(view.externalId()).isEqualTo("8123");
        });
        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("listAttempts() leaves performedBy empty when the user is unknown")
    void unknownUserHasNoUsername() {
        UserId actingUser = UserId.newId();
        when(reader.findAttempts(any(), any())).thenReturn(pageOf(viewOf(actingUser.uuid().toString())));
        when(userService.findUserById(actingUser)).thenReturn(Optional.empty());

        assertThat(service().listAttempts(AttemptFilter.all(), PAGE).getContent())
                .singleElement().satisfies(view -> assertThat(view.performedBy()).isNull());
    }

    @Test
    @DisplayName("listAttempts() treats an acting user that is not a UUID as unknown instead of failing the page")
    void nonUuidActingUserIsUnknown() {
        when(reader.findAttempts(any(), any())).thenReturn(pageOf(viewOf("not-a-uuid")));

        assertThat(service().listAttempts(AttemptFilter.all(), PAGE).getContent())
                .singleElement().satisfies(view -> assertThat(view.performedBy()).isNull());
        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("listAttempts() leaves performedBy empty for an automatic attempt without looking a user up")
    void automaticAttemptHasNoUsername() {
        when(reader.findAttempts(any(), any())).thenReturn(pageOf(viewOf(null)));

        assertThat(service().listAttempts(AttemptFilter.all(), PAGE).getContent())
                .singleElement().satisfies(view -> assertThat(view.performedBy()).isNull());
        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("listAttempts() of one record resolves the acting user's username the same way")
    void attemptsOfRecordResolveUsername() {
        SyncRecordId record = SyncRecordId.newId();
        UserId actingUser = UserId.newId();
        AttemptFilter filter = new AttemptFilter(true, null, null, null, null, record);
        when(reader.findAttempts(filter, PAGE)).thenReturn(pageOf(viewOf(actingUser.uuid().toString())));
        when(userService.findUserById(actingUser)).thenReturn(Optional.of(User.createdUser("ZBM9000")));

        assertThat(service().listAttempts(filter, PAGE).getContent())
                .singleElement().satisfies(view -> assertThat(view.performedBy()).isEqualTo("ZBM9000"));
    }

    @Test
    @DisplayName("listRecordsIn() is empty for no statuses without reading anything")
    void emptyStatusesGiveNoRecords() {
        assertThat(service().listRecordsIn(Set.of())).isEmpty();

        verifyNoInteractions(reader, attemptRepository);
    }

    @Test
    @DisplayName("listRecordsIn() counts failed attempts since the last success or reset, ignoring outages")
    void countsFailedAttemptsSinceLastSuccess() {
        RecordRow failed = row("e-failed", SyncStatus.FAILED, BASE);
        RecordRow reset = row("e-reset", SyncStatus.CONFLICT, null);
        RecordRow neverAttempted = row("e-none", SyncStatus.CONFLICT, null);
        when(reader.findRecordsIn(Set.of(SyncStatus.CONFLICT, SyncStatus.FAILED)))
                .thenReturn(List.of(failed, reset, neverAttempted));
        when(attemptRepository.findByRecordIdOrderByStartedAtDesc(failed.id())).thenReturn(List.of(
                attempt(5, null, SyncOutcome.FAILED, null),
                attempt(4, null, SyncOutcome.OUTAGE, null),
                attempt(3, null, SyncOutcome.FAILED, null),
                attempt(2, SyncDirection.INWARD, SyncOutcome.SUCCESS, null),
                attempt(1, SyncDirection.INWARD, SyncOutcome.FAILED, null)));
        when(attemptRepository.findByRecordIdOrderByStartedAtDesc(reset.id())).thenReturn(List.of(
                attempt(3, null, SyncOutcome.CONFLICT, null),
                attempt(2, null, SyncOutcome.RESET, null),
                attempt(1, null, SyncOutcome.FAILED, null)));
        when(attemptRepository.findByRecordIdOrderByStartedAtDesc(neverAttempted.id())).thenReturn(List.of(
                attempt(2, null, SyncOutcome.FAILED, null),
                attempt(1, null, SyncOutcome.FAILED, null)));

        List<RecordView> views = service().listRecordsIn(Set.of(SyncStatus.CONFLICT, SyncStatus.FAILED));

        assertThat(views).extracting(v -> v.target().entityId() + "=" + v.failedAttemptsSinceLastSuccess())
                .containsExactly("e-failed=2", "e-reset=1", "e-none=2");
        assertThat(views.get(0).lastSuccessfulSyncAt()).isEqualTo(BASE);
        assertThat(views.get(0).externalId()).isEqualTo("ext-e-failed");
        assertThat(views.get(0).status()).isEqualTo(SyncStatus.FAILED);
    }

    private static RecordRow row(String entityId, SyncStatus status, Instant lastSuccess) {
        return new RecordRow(SyncRecordId.newId(), new SyncTarget(SyncEntityType.EVENT, entityId),
                "ext-" + entityId, status, lastSuccess);
    }
}

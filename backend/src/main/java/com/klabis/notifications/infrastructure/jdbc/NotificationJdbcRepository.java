package com.klabis.notifications.infrastructure.jdbc;

import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.UUID;

@Repository
interface NotificationJdbcRepository extends CrudRepository<NotificationMemento, UUID> {

    @Modifying
    @Query("UPDATE notifications.notification SET read_at = :readAt WHERE recipient_id = :recipientId AND read_at IS NULL")
    int markAllRead(@Param("recipientId") UUID recipientId, @Param("readAt") Instant readAt);

    @Modifying
    @Query("DELETE FROM notifications.notification WHERE occurred_at < :threshold")
    int deleteByOccurredAtBefore(@Param("threshold") Instant threshold);
}

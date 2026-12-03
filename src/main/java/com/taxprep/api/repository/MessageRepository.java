package com.taxprep.api.repository;

import com.taxprep.api.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    List<Message> findByEngagementIdOrderBySentAtAscIdAsc(Long engagementId);

    /** Marks the other side's unread messages as read. fromClient = whose messages are being read. */
    @Modifying
    @Query("update Message m set m.readAt = :now where m.engagement.id = :engagementId and m.fromClient = :fromClient and m.readAt is null")
    int markRead(@Param("engagementId") Long engagementId, @Param("fromClient") boolean fromClient, @Param("now") Instant now);

    long countByEngagementIdAndFromClientAndReadAtIsNull(Long engagementId, boolean fromClient);

    /** Staff inbox: engagements with unread client messages. Rows: [engagementId, unread, latest sent at]. */
    @Query("""
        select m.engagement.id, count(m), max(m.sentAt) from Message m
        where m.fromClient = true and m.readAt is null
        group by m.engagement.id
        order by max(m.sentAt) desc
        """)
    List<Object[]> unreadFromClients();
}

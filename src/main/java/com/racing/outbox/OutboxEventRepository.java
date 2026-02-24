package com.racing.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEventEntity, Long> {

    List<OutboxEventEntity> findFirst500ByProcessedFalseOrderByIdAsc();

    @Modifying
    @Query("UPDATE OutboxEventEntity outboxEvent SET outboxEvent.processed = true, outboxEvent.processedAt = :now WHERE outboxEvent.id IN :ids")
    void markProcessedByIds(@Param("ids") List<Long> ids, @Param("now") OffsetDateTime now);
}

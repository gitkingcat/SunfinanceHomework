package com.racing.repository;

import com.racing.model.RaceEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RaceJpaRepository
        extends JpaRepository<RaceEntity, UUID>, JpaSpecificationExecutor<RaceEntity> {

    @Modifying
    @Query("UPDATE RaceEntity race " +
           "SET race.status = com.racing.model.RaceStatus.ACTIVE, race.startedAt = CURRENT_TIMESTAMP, race.updatedAt = CURRENT_TIMESTAMP " +
           "WHERE race.id = :id AND race.status = com.racing.model.RaceStatus.PENDING")
    int startIfPending(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT race FROM RaceEntity race WHERE race.status = com.racing.model.RaceStatus.ACTIVE")
    List<RaceEntity> findAllActiveWithLock();

    @Query("SELECT race FROM RaceEntity race WHERE race.status = com.racing.model.RaceStatus.ACTIVE")
    List<RaceEntity> findAllActive();
}

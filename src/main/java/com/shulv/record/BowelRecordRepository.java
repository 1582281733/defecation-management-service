package com.shulv.record;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BowelRecordRepository extends JpaRepository<BowelRecord, Long> {

    List<BowelRecord> findByUserIdOrderByStartTimeAsc(Long userId);

    List<BowelRecord> findByUserIdAndStatus(Long userId, RecordStatus status);

    boolean existsByUserIdAndStatus(Long userId, RecordStatus status);

    BowelRecord findFirstByUserIdAndStatusOrderByIdAsc(Long userId, RecordStatus status);

    BowelRecord findFirstByUserIdAndEndTimeIsNotNullOrderByEndTimeDesc(Long userId);

    BowelRecord findByIdAndUserId(Long id, Long userId);

    List<BowelRecord> findTop100ByUserIdAndEndTimeIsNotNullOrderByEndTimeDesc(Long userId);

    @Query("select distinct r.userId from BowelRecord r where r.status = :status")
    List<Long> findUserIdsByStatus(@Param("status") RecordStatus status);
}

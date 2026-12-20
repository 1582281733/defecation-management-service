package com.shulv.reminder;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface ReminderRepository extends JpaRepository<Reminder, Long> {

    List<Reminder> findByUserIdAndTypeIn(Long userId, Collection<ReminderType> types);

    List<Reminder> findByUserIdAndRecordId(Long userId, Long recordId);

    List<Reminder> findTop20ByUserIdAndStatusAndDueAtLessThanEqualOrderByDueAtAsc(
            Long userId, ReminderStatus status, LocalDateTime dueAt);

    List<Reminder> findByUserIdAndTypeAndStatus(Long userId, ReminderType type, ReminderStatus status);

    boolean existsByUserIdAndTypeAndScheduleDate(Long userId, ReminderType type, LocalDate scheduleDate);
}

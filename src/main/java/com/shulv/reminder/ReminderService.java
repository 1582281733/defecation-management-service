package com.shulv.reminder;

import com.shulv.common.AppTimes;
import com.shulv.preference.PreferenceService;
import com.shulv.preference.UserPreference;
import com.shulv.record.BowelRecord;
import com.shulv.record.BowelRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReminderService {

    private final ReminderRepository reminderRepository;
    private final BowelRecordRepository recordRepository;
    private final PreferenceService preferenceService;

    public ReminderService(ReminderRepository reminderRepository, BowelRecordRepository recordRepository,
                           PreferenceService preferenceService) {
        this.reminderRepository = reminderRepository;
        this.recordRepository = recordRepository;
        this.preferenceService = preferenceService;
    }

    @Transactional
    public void reconcile(long userId) {
        UserPreference pref = preferenceService.getOrCreate(userId);
        List<BowelRecord> records = recordRepository.findByUserIdOrderByStartTimeAsc(userId);
        Map<String, Reminder> index = loadPostReminders(userId);
        List<Reminder> dirty = new ArrayList<Reminder>();
        for (BowelRecord record : records) {
            if (record.getEndTime() == null) {
                continue;
            }
            alignRecord(record, records, pref, index, dirty);
        }
        if (!dirty.isEmpty()) {
            reminderRepository.saveAll(dirty);
        }
    }

    @Transactional
    public void syncDaily(UserPreference pref) {
        if (!pref.isScheduleEnabled()) {
            cancelPendingDaily(pref.getUserId());
            return;
        }
        ensureDaily(pref.getUserId());
    }

    @Transactional
    public void ensureDaily(long userId) {
        UserPreference pref = preferenceService.getOrCreate(userId);
        if (!pref.isScheduleEnabled()) {
            return;
        }
        LocalDateTime now = AppTimes.now();
        if (now.toLocalTime().isBefore(pref.getScheduleTime())) {
            return;
        }
        if (alreadyScheduled(pref, now.toLocalDate())) {
            return;
        }
        createDaily(userId, pref.getScheduleTime(), now);
    }

    @Transactional(readOnly = true)
    public List<ReminderResponse> findDue(long userId) {
        List<Reminder> due = reminderRepository.findTop20ByUserIdAndStatusAndDueAtLessThanEqualOrderByDueAtAsc(
                userId, ReminderStatus.PENDING, AppTimes.now());
        List<ReminderResponse> result = new ArrayList<ReminderResponse>();
        for (Reminder reminder : due) {
            result.add(ReminderResponse.from(reminder));
        }
        return result;
    }

    @Transactional
    public void deleteForRecord(long userId, long recordId) {
        List<Reminder> reminders = reminderRepository.findByUserIdAndRecordId(userId, recordId);
        if (reminders.isEmpty()) {
            return;
        }
        reminderRepository.deleteAll(reminders);
    }

    @Transactional
    public void ack(long userId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        int count = 0;
        for (Long id : ids) {
            if (count >= 20) {
                return;
            }
            ackOne(userId, id);
            count++;
        }
    }

    private void alignRecord(BowelRecord record, List<BowelRecord> records, UserPreference pref,
                             Map<String, Reminder> index, List<Reminder> dirty) {
        ReminderPolicy.Action action = actionFor(record, records, pref);
        int first = pref.getFirstOffsetMinutes();
        int second = pref.getSecondOffsetMinutes();
        alignOne(index, dirty, record, ReminderType.POST_FIRST, action == ReminderPolicy.Action.CANCEL_BOTH,
                record.getEndTime().plusMinutes(first), first);
        alignOne(index, dirty, record, ReminderType.POST_SECOND, action != ReminderPolicy.Action.KEEP_BOTH,
                record.getEndTime().plusMinutes(second), second);
    }

    private ReminderPolicy.Action actionFor(BowelRecord record, List<BowelRecord> records, UserPreference pref) {
        List<LocalDateTime> starts = new ArrayList<LocalDateTime>();
        for (BowelRecord other : records) {
            if (!other.getId().equals(record.getId())) {
                starts.add(other.getStartTime());
            }
        }
        return ReminderPolicy.forLaterStarts(record.getEndTime(), starts,
                pref.getFirstOffsetMinutes(), pref.getSecondOffsetMinutes());
    }

    private void alignOne(Map<String, Reminder> index, List<Reminder> dirty, BowelRecord record,
                          ReminderType type, boolean cancel, LocalDateTime due, int offsetMinutes) {
        String mapKey = key(record.getId(), type);
        Reminder reminder = index.get(mapKey);
        if (reminder == null) {
            reminder = newPostReminder(record, type);
            index.put(mapKey, reminder);
        }
        if (reminder.getStatus() == ReminderStatus.DELIVERED) {
            return;
        }
        if (cancel) {
            markCancelled(reminder, dirty);
            return;
        }
        reminder.setStatus(ReminderStatus.PENDING);
        reminder.setDueAt(due);
        reminder.setTitle(ReminderTexts.postTitle(offsetMinutes));
        reminder.setBody(ReminderTexts.postBody(offsetMinutes));
        dirty.add(reminder);
    }

    private void markCancelled(Reminder reminder, List<Reminder> dirty) {
        if (reminder.getStatus() == ReminderStatus.CANCELLED) {
            return;
        }
        reminder.setStatus(ReminderStatus.CANCELLED);
        dirty.add(reminder);
    }

    private Reminder newPostReminder(BowelRecord record, ReminderType type) {
        Reminder reminder = new Reminder();
        reminder.setUserId(record.getUserId());
        reminder.setRecordId(record.getId());
        reminder.setType(type);
        reminder.setStatus(ReminderStatus.PENDING);
        reminder.setDueAt(record.getEndTime());
        reminder.setTitle("便后提醒");
        reminder.setBody("等待计算提醒时间");
        reminder.setCreatedAt(AppTimes.now());
        return reminder;
    }

    private Map<String, Reminder> loadPostReminders(long userId) {
        List<Reminder> existing = reminderRepository.findByUserIdAndTypeIn(userId,
                Arrays.asList(ReminderType.POST_FIRST, ReminderType.POST_SECOND));
        Map<String, Reminder> index = new HashMap<String, Reminder>();
        for (Reminder reminder : existing) {
            index.put(key(reminder.getRecordId(), reminder.getType()), reminder);
        }
        return index;
    }

    private void createDaily(long userId, LocalTime time, LocalDateTime now) {
        Reminder reminder = new Reminder();
        reminder.setUserId(userId);
        reminder.setType(ReminderType.DAILY_SCHEDULE);
        reminder.setStatus(ReminderStatus.PENDING);
        reminder.setScheduleDate(now.toLocalDate());
        reminder.setDueAt(now);
        reminder.setTitle(ReminderTexts.DAILY_TITLE);
        reminder.setBody(ReminderTexts.dailyBody(time));
        reminder.setCreatedAt(now);
        reminderRepository.save(reminder);
        preferenceService.markScheduled(userId, now.toLocalDate());
    }

    private boolean alreadyScheduled(UserPreference pref, LocalDate today) {
        if (today.equals(pref.getLastScheduleDate())) {
            return true;
        }
        if (reminderRepository.existsByUserIdAndTypeAndScheduleDate(
                pref.getUserId(), ReminderType.DAILY_SCHEDULE, today)) {
            preferenceService.markScheduled(pref.getUserId(), today);
            return true;
        }
        return false;
    }

    private void cancelPendingDaily(long userId) {
        List<Reminder> pending = reminderRepository.findByUserIdAndTypeAndStatus(
                userId, ReminderType.DAILY_SCHEDULE, ReminderStatus.PENDING);
        for (Reminder reminder : pending) {
            reminder.setStatus(ReminderStatus.CANCELLED);
        }
    }

    private void ackOne(long userId, Long id) {
        if (id == null) {
            return;
        }
        Reminder reminder = reminderRepository.findById(id).orElse(null);
        if (!ownedBy(reminder, userId)) {
            return;
        }
        if (reminder.getStatus() != ReminderStatus.PENDING) {
            return;
        }
        reminder.setStatus(ReminderStatus.DELIVERED);
        reminder.setDeliveredAt(AppTimes.now());
    }

    private boolean ownedBy(Reminder reminder, long userId) {
        return reminder != null && reminder.getUserId().equals(Long.valueOf(userId));
    }

    private String key(Long recordId, ReminderType type) {
        return recordId + ":" + type.name();
    }
}

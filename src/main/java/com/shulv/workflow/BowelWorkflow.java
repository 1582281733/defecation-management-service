package com.shulv.workflow;

import com.shulv.preference.PreferenceRequest;
import com.shulv.preference.PreferenceResponse;
import com.shulv.preference.PreferenceService;
import com.shulv.preference.UserPreference;
import com.shulv.record.BowelRecord;
import com.shulv.record.CurrentSessionResponse;
import com.shulv.record.ManualRecordRequest;
import com.shulv.record.RecordResponse;
import com.shulv.record.RecordService;
import com.shulv.reminder.ReminderResponse;
import com.shulv.reminder.ReminderService;
import com.shulv.common.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class BowelWorkflow {

    private final RecordService recordService;
    private final ReminderService reminderService;
    private final PreferenceService preferenceService;

    public BowelWorkflow(RecordService recordService, ReminderService reminderService,
                         PreferenceService preferenceService) {
        this.recordService = recordService;
        this.reminderService = reminderService;
        this.preferenceService = preferenceService;
    }

    @Transactional
    public boolean closeAndReconcile(long userId) {
        if (!recordService.closeExpired(userId)) {
            return false;
        }
        reminderService.reconcile(userId);
        return true;
    }

    @Transactional
    public RecordResponse start(long userId) {
        closeAndReconcile(userId);
        BowelRecord record = recordService.start(userId);
        reminderService.reconcile(userId);
        return RecordResponse.from(record);
    }

    @Transactional
    public RecordResponse end(long userId) {
        boolean autoClosed = closeAndReconcile(userId);
        if (recordService.findOngoing(userId) == null) {
            return endedOrReject(userId, autoClosed);
        }
        return finishManual(userId);
    }

    @Transactional
    public RecordResponse addManual(long userId, ManualRecordRequest request) {
        closeAndReconcile(userId);
        BowelRecord record = recordService.addManual(userId, request);
        reminderService.reconcile(userId);
        return RecordResponse.from(record);
    }

    @Transactional
    public CurrentSessionResponse current(long userId) {
        closeAndReconcile(userId);
        reminderService.reconcile(userId);
        BowelRecord ongoing = recordService.findOngoing(userId);
        if (ongoing == null) {
            return CurrentSessionResponse.idle();
        }
        return CurrentSessionResponse.ongoing(RecordResponse.from(ongoing));
    }

    @Transactional
    public List<RecordResponse> list(long userId) {
        closeAndReconcile(userId);
        reminderService.reconcile(userId);
        return map(recordService.recent(userId));
    }

    @Transactional
    public void delete(long userId, long recordId) {
        closeAndReconcile(userId);
        BowelRecord record = recordService.requireDeletable(userId, recordId);
        reminderService.deleteForRecord(userId, record.getId());
        recordService.delete(record);
        reminderService.reconcile(userId);
    }

    @Transactional
    public PreferenceResponse preference(long userId) {
        return PreferenceResponse.from(preferenceService.getOrCreate(userId));
    }

    @Transactional
    public PreferenceResponse updatePreference(long userId, PreferenceRequest request) {
        UserPreference pref = preferenceService.update(userId, request);
        reminderService.reconcile(userId);
        reminderService.syncDaily(pref);
        return PreferenceResponse.from(pref);
    }

    @Transactional
    public List<ReminderResponse> due(long userId) {
        closeAndReconcile(userId);
        reminderService.reconcile(userId);
        reminderService.syncDaily(preferenceService.getOrCreate(userId));
        return reminderService.findDue(userId);
    }

    @Transactional
    public void ack(long userId, List<Long> ids) {
        reminderService.ack(userId, ids);
    }

    private RecordResponse endedOrReject(long userId, boolean autoClosed) {
        if (!autoClosed) {
            throw new ApiException(400, "没有进行中的排便");
        }
        BowelRecord latest = recordService.latestEnded(userId);
        if (latest == null) {
            throw new ApiException(400, "没有进行中的排便");
        }
        return RecordResponse.from(latest);
    }

    private RecordResponse finishManual(long userId) {
        BowelRecord ended = recordService.end(userId);
        reminderService.reconcile(userId);
        return RecordResponse.from(ended);
    }

    private List<RecordResponse> map(List<BowelRecord> records) {
        List<RecordResponse> result = new ArrayList<RecordResponse>();
        for (BowelRecord record : records) {
            result.add(RecordResponse.from(record));
        }
        return result;
    }
}

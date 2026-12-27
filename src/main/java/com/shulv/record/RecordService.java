package com.shulv.record;

import com.shulv.common.ApiException;
import com.shulv.common.AppTimes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class RecordService {

    private static final Logger log = LoggerFactory.getLogger(RecordService.class);

    private final BowelRecordRepository repository;

    public RecordService(BowelRecordRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public BowelRecord start(long userId) {
        if (repository.existsByUserIdAndStatus(userId, RecordStatus.ONGOING)) {
            throw new ApiException(409, "当前已有一次排便正在记录");
        }
        BowelRecord record = new BowelRecord();
        record.setUserId(userId);
        record.setStartTime(AppTimes.now());
        record.setStatus(RecordStatus.ONGOING);
        record.setCreatedAt(AppTimes.now());
        return repository.save(record);
    }

    @Transactional
    public BowelRecord end(long userId) {
        BowelRecord record = findOngoing(userId);
        if (record == null) {
            throw new ApiException(400, "没有进行中的排便");
        }
        record.setEndTime(AppTimes.now());
        record.setStatus(RecordStatus.COMPLETED);
        return repository.save(record);
    }

    @Transactional
    public BowelRecord addManual(long userId, ManualRecordRequest request) {
        LocalDateTime start = ManualRecordRules.parse(request.startTime, "请填写开始时间");
        LocalDateTime end = ManualRecordRules.parse(request.endTime, "请填写结束时间");
        ManualRecordRules.validate(start, end, AppTimes.now());
        BowelRecord record = new BowelRecord();
        record.setUserId(userId);
        record.setStartTime(start);
        record.setEndTime(end);
        record.setStatus(RecordStatus.COMPLETED);
        record.setCreatedAt(AppTimes.now());
        return repository.save(record);
    }

    @Transactional
    public boolean closeExpired(long userId) {
        List<BowelRecord> ongoing = repository.findByUserIdAndStatus(userId, RecordStatus.ONGOING);
        LocalDateTime now = AppTimes.now();
        boolean changed = false;
        for (BowelRecord record : ongoing) {
            if (closeOne(record, now)) {
                changed = true;
            }
        }
        return changed;
    }

    public BowelRecord findOngoing(long userId) {
        return repository.findFirstByUserIdAndStatusOrderByIdAsc(userId, RecordStatus.ONGOING);
    }

    public BowelRecord latestEnded(long userId) {
        return repository.findFirstByUserIdAndEndTimeIsNotNullOrderByEndTimeDesc(userId);
    }

    public List<BowelRecord> recent(long userId) {
        return repository.findTop100ByUserIdAndEndTimeIsNotNullOrderByEndTimeDesc(userId);
    }

    public BowelRecord requireDeletable(long userId, long id) {
        BowelRecord record = repository.findByIdAndUserId(id, userId);
        if (record == null) {
            throw new ApiException(404, "记录不存在");
        }
        if (record.getEndTime() == null) {
            throw new ApiException(400, "进行中的记录不能删除");
        }
        return record;
    }

    @Transactional
    public void delete(BowelRecord record) {
        repository.delete(record);
    }

    public List<BowelRecord> allByStart(long userId) {
        return repository.findByUserIdOrderByStartTimeAsc(userId);
    }

    public List<Long> findOngoingUserIds() {
        return repository.findUserIdsByStatus(RecordStatus.ONGOING);
    }

    private boolean closeOne(BowelRecord record, LocalDateTime now) {
        if (!SessionRules.isExpired(record.getStartTime(), now)) {
            return false;
        }
        record.setEndTime(SessionRules.autoEndTime(record.getStartTime()));
        record.setStatus(RecordStatus.AUTO_COMPLETED);
        repository.save(record);
        log.info("自动结束排便记录 id={} userId={}", record.getId(), record.getUserId());
        return true;
    }
}

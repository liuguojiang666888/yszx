package com.yunshu.zhixue.support.operationlog;

import com.yunshu.zhixue.common.util.TimeConverter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 操作日志异步落库（04 §5.11：@Async + 事务提交后写入；无事务时立即执行；
 * 失败仅记日志不影响主流程）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationLogListener {

    private final OperationLogRecordMapper operationLogRecordMapper;

    @Async("appExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOperationLog(OperationLogEvent event) {
        try {
            OperationLogRecord record = new OperationLogRecord();
            record.setUserId(event.userId());
            record.setUsername(event.username());
            record.setAction(event.action());
            record.setTargetType(event.targetType());
            record.setTargetName(event.targetName());
            record.setIp(event.ip());
            record.setCreatedAt(TimeConverter.nowUtc());
            operationLogRecordMapper.insert(record);
        } catch (Exception e) {
            log.error("操作日志落库失败：action={} target={}", event.action(), event.targetName(), e);
        }
    }
}

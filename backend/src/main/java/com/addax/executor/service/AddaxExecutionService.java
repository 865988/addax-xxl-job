package com.addax.executor.service;

import com.addax.executor.addax.AddaxProcessExecutor;
import com.addax.executor.common.BusinessException;
import com.addax.executor.entity.JobInfo;
import com.addax.executor.entity.JobLog;
import com.addax.executor.mapper.JobInfoMapper;
import com.addax.executor.mapper.JobLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.function.Consumer;

@Slf4j
@Service
@RequiredArgsConstructor
public class AddaxExecutionService {

    private final JobInfoMapper jobInfoMapper;
    private final JobLogMapper jobLogMapper;
    private final AddaxProcessExecutor processExecutor;

    /**
     * Executes an Addax job (triggered either manually for verification or via XXL-JOB).
     * Persists full audit/execution logs into job_log and updates job_info.last_handle_code.
     */
    public JobLog executeJob(
            Integer jobId,
            String triggerSource,
            String rawExecutorParam,
            String overrideReplaceParam,
            String overrideJvmParam,
            Consumer<String> realtimeLogger) {
        JobInfo jobInfo = jobInfoMapper.selectById(jobId);
        if (jobInfo == null) {
            throw new BusinessException(404, "未找到待执行的 Addax 任务: jobId=" + jobId);
        }

        JobLog logEntity = new JobLog();
        logEntity.setJobGroup(jobInfo.getJobGroup() != null ? jobInfo.getJobGroup() : 1);
        logEntity.setJobId(jobInfo.getId());
        logEntity.setJobDesc(jobInfo.getJobDesc());
        logEntity.setExecutorAddress(triggerSource);
        logEntity.setExecutorHandler(jobInfo.getExecutorHandler() != null ? jobInfo.getExecutorHandler() : "addaxJobHandler");
        logEntity.setExecutorParam(rawExecutorParam);
        logEntity.setExecutorFailRetryCount(jobInfo.getExecutorFailRetryCount() != null ? jobInfo.getExecutorFailRetryCount() : 0);
        logEntity.setTriggerTime(LocalDateTime.now());
        logEntity.setTriggerCode(200);
        logEntity.setTriggerMsg("已触发执行，来源: " + triggerSource);
        logEntity.setHandleCode(0);
        logEntity.setAlarmStatus(0);
        jobLogMapper.insert(logEntity);

        AddaxProcessExecutor.ExecutionOutcome outcome = processExecutor.execute(
                jobInfo,
                logEntity.getId(),
                overrideReplaceParam,
                overrideJvmParam,
                realtimeLogger
        );

        int handleCode = outcome.isSuccess() ? 200 : 500;
        logEntity.setHandleTime(LocalDateTime.now());
        logEntity.setHandleCode(handleCode);
        logEntity.setProcessId(outcome.getProcessId());
        logEntity.setTriggerMsg("来源: " + triggerSource
                + "\n日志文件: " + outcome.getLogFilePath()
                + "\n命令: " + outcome.getCommandSummary());
        logEntity.setHandleMsg(outcome.getFullLog());
        jobLogMapper.updateById(logEntity);

        jobInfo.setLastHandleCode(handleCode);
        jobInfo.setTriggerLastTime(System.currentTimeMillis());
        jobInfo.setUpdateTime(LocalDateTime.now());
        jobInfoMapper.updateById(jobInfo);

        log.info("Addax job {} finished via {} with handleCode={}, logId={}",
                jobId, triggerSource, handleCode, logEntity.getId());
        return logEntity;
    }
}

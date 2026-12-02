package com.addax.executor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("job_log")
public class JobLog {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Integer jobGroup;

    private Integer jobId;

    private String jobDesc;

    /**
     * Execution source identifier, e.g. MANUAL:<username> or XXL-JOB:<executorAddress>
     */
    private String executorAddress;

    private String executorHandler;

    private String executorParam;

    private String executorShardingParam;

    private Integer executorFailRetryCount;

    private LocalDateTime triggerTime;

    private Integer triggerCode;

    private String triggerMsg;

    private LocalDateTime handleTime;

    /**
     * 0 = running, 200 = success, 500 = failed
     */
    private Integer handleCode;

    private String handleMsg;

    private Integer alarmStatus;

    private String processId;

    private Long maxId;
}

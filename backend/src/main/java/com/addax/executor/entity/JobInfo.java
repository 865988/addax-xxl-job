package com.addax.executor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("job_info")
public class JobInfo {
    @TableId(type = IdType.AUTO)
    private Integer id;

    private Integer jobGroup;

    private String jobCron;

    private String jobDesc;

    private Integer projectId;

    private LocalDateTime addTime;

    private LocalDateTime updateTime;

    private Integer userId;

    private String alarmEmail;

    private String executorRouteStrategy;

    private String executorHandler;

    private String executorParam;

    private String executorBlockStrategy;

    private Integer executorTimeout;

    private Integer executorFailRetryCount;

    private String glueType;

    private String glueSource;

    private String glueRemark;

    private LocalDateTime glueUpdatetime;

    private String childJobid;

    private Integer triggerStatus;

    private Long triggerLastTime;

    private Long triggerNextTime;

    private String jobJson;

    private String replaceParam;

    private String jvmParam;

    private LocalDateTime incStartTime;

    private String partitionInfo;

    /**
     * 0 = never run, 200 = success, 500 = failed
     */
    private Integer lastHandleCode;

    private String replaceParamType;

    private String readerTable;

    private String primaryKey;

    private String incStartId;

    /**
     * 0 = full, 1 = primary key incremental, 2 = time incremental
     */
    private Integer incrementType;

    private Long datasourceId;

    @TableField(exist = false)
    private String projectName;

    @TableField(exist = false)
    private String readerPlugin;

    @TableField(exist = false)
    private String writerPlugin;
}

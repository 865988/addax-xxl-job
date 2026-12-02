package com.addax.executor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("job_template")
public class JobTemplate {
    @TableId(type = IdType.AUTO)
    private Integer id;

    private Integer jobGroup;

    private String jobCron;

    private String jobDesc;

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

    private Long triggerLastTime;

    private Long triggerNextTime;

    private String jobJson;

    private String jvmParam;

    private Integer projectId;

    @TableField(exist = false)
    private String projectName;
}

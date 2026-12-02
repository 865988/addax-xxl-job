package com.addax.executor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("job_project")
public class JobProject {
    @TableId(type = IdType.AUTO)
    private Integer id;

    private String name;

    private String description;

    private Integer userId;

    /**
     * 1 = enabled, 0 = disabled/deleted
     */
    private Integer flag;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableField(exist = false)
    private Long jobCount;

    @TableField(exist = false)
    private Long templateCount;

    @TableField(exist = false)
    private Long memberCount;

    @TableField(exist = false)
    private String creatorName;
}

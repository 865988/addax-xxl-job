package com.addax.executor.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("job_jdbc_datasource")
public class JobJdbcDatasource {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String datasourceName;

    /**
     * mysql / postgresql / oracle
     */
    private String datasource;

    private String datasourceGroup;

    private String databaseName;

    private String jdbcUsername;

    /**
     * Stored encrypted (AES-256-GCM). Masked in API responses.
     */
    private String jdbcPassword;

    private String jdbcUrl;

    private String jdbcDriverClass;

    private String zkAdress;

    /**
     * 0 = deleted, 1 = enabled, 2 = disabled
     */
    private Integer status;

    private String createBy;

    private LocalDateTime createDate;

    private String updateBy;

    private LocalDateTime updateDate;

    private String comments;

    @TableField(exist = false)
    private Boolean passwordConfigured;
}

package com.addax.executor.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class SingleBuildRequest {
    // --- Reader configuration ---
    @NotNull(message = "请选择 Reader 数据源")
    private Long readerDatasourceId;
    private String readerSchema;
    private String readerTable;
    private List<String> readerColumns;
    private String querySql;
    private String where;
    private String splitPk;
    private Boolean autoPk = false;
    private Integer fetchSize = 2048;
    private List<String> readerPreSql;
    private List<String> readerSession;

    // --- Writer configuration ---
    @NotNull(message = "请选择 Writer 数据源")
    private Long writerDatasourceId;
    private String writerSchema;
    private String writerTable;
    private List<String> writerColumns;
    private String writeMode = "insert";
    private List<String> writerPreSql;
    private List<String> writerPostSql;
    private List<String> writerSession;
    private Integer batchSize = 1024;

    // --- Addax setting ---
    private Integer channel = 3;
    private Long byteSpeed = -1L;
    private Integer errorRecordLimit = 0;
    private Double errorPercentageLimit = 0.02;

    // --- Job metadata (for saving into job_info) ---
    private Integer projectId;
    private Integer templateId;
    private String jobDesc;
    private String jobCron;
    private String jvmParam;
    private String replaceParam;
    private String replaceParamType;
    private Integer incrementType = 0;
    private String primaryKey;
    private String incStartId;
    private LocalDateTime incStartTime;
    /**
     * Optional user-edited JSON override when saving directly from step 4.
     */
    private String customJobJson;
}

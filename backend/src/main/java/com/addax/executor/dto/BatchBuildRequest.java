package com.addax.executor.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class BatchBuildRequest {
    @NotNull(message = "请选择所属项目")
    private Integer projectId;

    private Integer templateId;

    @NotNull(message = "请选择 Reader 数据源")
    private Long readerDatasourceId;
    private String readerSchema;

    @NotNull(message = "请选择 Writer 数据源")
    private Long writerDatasourceId;
    private String writerSchema;

    @NotEmpty(message = "请至少选择一张需要构建的表")
    private List<BatchTableMapping> tableMappings;

    private String writeMode = "insert";
    private String preSqlTemplate;
    private String postSqlTemplate;
    private Integer batchSize = 1024;
    private Integer fetchSize = 2048;
    private Integer channel = 3;
    private Long byteSpeed = -1L;
    private Integer errorRecordLimit = 0;
    private Double errorPercentageLimit = 0.02;
    private String jvmParam;
    private String replaceParam;
    private String jobDescPrefix;
    /**
     * If true and tableMappings[i].readerColumns is empty, try to fetch columns via JDBC metadata.
     * Falls back to ["*"] if metadata cannot be read.
     */
    private Boolean autoFetchColumns = true;

    @Data
    public static class BatchTableMapping {
        private String readerTable;
        private String writerTable;
        private List<String> readerColumns;
        private List<String> writerColumns;
        private String splitPk;
        private String where;
        private String jobDesc;
    }
}

package com.addax.executor.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchBuildResult {
    private int total;
    private int successCount;
    private int failCount;
    private List<ItemResult> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemResult {
        private Integer jobId;
        private String jobDesc;
        private String readerTable;
        private String writerTable;
        private boolean success;
        private String message;
        private String jobJson;
    }
}

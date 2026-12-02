package com.addax.executor.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatasourceTestResult {
    private boolean success;
    private String message;
    private long latencyMs;
    private String databaseProductName;
    private String databaseProductVersion;
}

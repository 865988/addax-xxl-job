package com.addax.executor.dto;

import lombok.Data;

@Data
public class ManualRunRequest {
    /**
     * Optional override for replaceParam (-p) during manual verification run
     */
    private String replaceParam;

    /**
     * Optional override for jvmParam (-j) during manual verification run
     */
    private String jvmParam;
}

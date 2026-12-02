package com.addax.executor.controller;

import com.addax.executor.common.ApiResponse;
import com.addax.executor.common.PageResult;
import com.addax.executor.entity.JobLog;
import com.addax.executor.service.LogRetentionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/logs")
@RequiredArgsConstructor
public class JobLogController {

    private final LogRetentionService logRetentionService;

    @GetMapping
    public ApiResponse<PageResult<JobLog>> page(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer jobId,
            @RequestParam(required = false) Integer handleCode,
            @RequestParam(required = false) String source) {
        return ApiResponse.ok(logRetentionService.pageLogs(page, size, jobId, handleCode, source));
    }

    @GetMapping("/{id}")
    public ApiResponse<JobLog> detail(@PathVariable Long id) {
        return ApiResponse.ok(logRetentionService.getLogById(id));
    }

    @GetMapping("/retention")
    public ApiResponse<LogRetentionService.RetentionPolicyInfo> retentionPolicy() {
        return ApiResponse.ok(logRetentionService.getPolicyInfo());
    }

    @PostMapping("/cleanup")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<LogRetentionService.CleanupSummary> triggerCleanup(
            @RequestParam(required = false) Integer days) {
        return ApiResponse.ok(logRetentionService.cleanupExpiredLogs(days));
    }
}

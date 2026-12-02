package com.addax.executor.controller;

import com.addax.executor.common.ApiResponse;
import com.addax.executor.dto.BatchBuildRequest;
import com.addax.executor.dto.BatchBuildResult;
import com.addax.executor.dto.SingleBuildRequest;
import com.addax.executor.entity.JobInfo;
import com.addax.executor.service.JobBuildService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/build")
@RequiredArgsConstructor
public class JobBuildController {

    private final JobBuildService jobBuildService;

    @PostMapping("/preview-single")
    public ApiResponse<String> previewSingle(@Valid @RequestBody SingleBuildRequest request) {
        return ApiResponse.ok(jobBuildService.previewSingle(request));
    }

    @PostMapping("/single")
    public ApiResponse<JobInfo> buildSingle(@Valid @RequestBody SingleBuildRequest request) {
        return ApiResponse.ok(jobBuildService.buildAndSaveSingle(request));
    }

    @PostMapping("/preview-batch")
    public ApiResponse<BatchBuildResult> previewBatch(@Valid @RequestBody BatchBuildRequest request) {
        return ApiResponse.ok(jobBuildService.previewBatch(request));
    }

    @PostMapping("/batch")
    public ApiResponse<BatchBuildResult> buildBatch(@Valid @RequestBody BatchBuildRequest request) {
        return ApiResponse.ok(jobBuildService.buildAndSaveBatch(request));
    }
}

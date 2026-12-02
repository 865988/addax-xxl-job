package com.addax.executor.controller;

import com.addax.executor.addax.AddaxJsonGeneratorService;
import com.addax.executor.common.ApiResponse;
import com.addax.executor.common.PageResult;
import com.addax.executor.dto.ManualRunRequest;
import com.addax.executor.entity.JobInfo;
import com.addax.executor.entity.JobLog;
import com.addax.executor.security.SecurityUtils;
import com.addax.executor.service.AddaxExecutionService;
import com.addax.executor.service.JobInfoService;
import com.addax.executor.service.LogRetentionService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/jobs")
@RequiredArgsConstructor
public class JobInfoController {

    private final JobInfoService jobInfoService;
    private final AddaxJsonGeneratorService jsonGeneratorService;
    private final AddaxExecutionService executionService;
    private final LogRetentionService logRetentionService;

    @Value("${xxl.job.executor.appname:addax-executor}")
    private String executorAppName;

    @GetMapping
    public ApiResponse<PageResult<JobInfo>> page(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer projectId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer lastHandleCode) {
        return ApiResponse.ok(jobInfoService.page(page, size, projectId, keyword, lastHandleCode));
    }

    @GetMapping("/{id}")
    public ApiResponse<JobInfo> getById(@PathVariable Integer id) {
        return ApiResponse.ok(jobInfoService.getById(id));
    }

    @PostMapping
    public ApiResponse<JobInfo> create(@RequestBody JobInfo job) {
        return ApiResponse.ok(jobInfoService.create(job));
    }

    @PutMapping("/{id}")
    public ApiResponse<JobInfo> update(@PathVariable Integer id, @RequestBody JobInfo job) {
        return ApiResponse.ok(jobInfoService.update(id, job));
    }

    @PostMapping("/{id}/clone")
    public ApiResponse<JobInfo> cloneJob(@PathVariable Integer id) {
        return ApiResponse.ok(jobInfoService.cloneJob(id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Integer id) {
        jobInfoService.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/batch-delete")
    public ApiResponse<Void> batchDelete(@RequestBody List<Integer> ids) {
        jobInfoService.batchDelete(ids);
        return ApiResponse.ok();
    }

    @PostMapping("/batch-project")
    public ApiResponse<Map<String, Object>> batchChangeProject(@RequestBody Map<String, Object> body) {
        Object idsObj = body.get("jobIds");
        Object projObj = body.get("projectId");
        List<Integer> jobIds = idsObj instanceof List<?> raw
                ? raw.stream().map(o -> Integer.parseInt(String.valueOf(o))).toList()
                : List.of();
        Integer targetProjectId = projObj != null ? Integer.parseInt(String.valueOf(projObj)) : null;
        int updated = jobInfoService.batchChangeProject(jobIds, targetProjectId);
        return ApiResponse.ok(Map.of("updated", updated));
    }

    @PostMapping("/validate-json")
    public ApiResponse<String> validateJson(@RequestBody Map<String, String> body) {
        return ApiResponse.ok(jsonGeneratorService.validateAndFormatJson(body.get("jobJson")));
    }

    /**
     * Manual single execution to verify Addax job_json correctness before scheduling in XXL-JOB.
     */
    @PostMapping("/{id}/run")
    public ApiResponse<JobLog> manualRun(
            @PathVariable Integer id,
            @RequestBody(required = false) ManualRunRequest req) {
        // Verify project-level permission before executing
        jobInfoService.getById(id);
        String replaceParam = req != null ? req.getReplaceParam() : null;
        String jvmParam = req != null ? req.getJvmParam() : null;
        String source = "MANUAL:" + SecurityUtils.currentUsername();
        String paramSummary = "{\"jobId\":" + id + "}";
        JobLog result = executionService.executeJob(id, source, paramSummary, replaceParam, jvmParam, null);
        return ApiResponse.ok(result);
    }

    @GetMapping("/{id}/logs")
    public ApiResponse<PageResult<JobLog>> jobLogs(
            @PathVariable Integer id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "15") int size) {
        return ApiResponse.ok(logRetentionService.pageLogs(page, size, id, null, null));
    }

    @GetMapping("/{id}/xxl-job-guide")
    public ApiResponse<Map<String, Object>> xxlJobGuide(@PathVariable Integer id) {
        JobInfo job = jobInfoService.getById(id);
        Map<String, Object> guide = new LinkedHashMap<>();
        guide.put("jobId", job.getId());
        guide.put("jobDesc", job.getJobDesc());
        guide.put("executorAppName", executorAppName);
        guide.put("glueType", "BEAN");
        guide.put("executorHandler", "addaxJobHandler");
        guide.put("simpleParam", String.valueOf(job.getId()));
        guide.put("jsonParam", String.format("{\"jobId\": %d%s%s}",
                job.getId(),
                job.getReplaceParam() != null && !job.getReplaceParam().isBlank()
                        ? ", \"replaceParam\": \"" + job.getReplaceParam().replace("\"", "\\\"") + "\"" : "",
                job.getJvmParam() != null && !job.getJvmParam().isBlank()
                        ? ", \"jvmParam\": \"" + job.getJvmParam().replace("\"", "\\\"") + "\"" : ""));
        guide.put("suggestedCron", job.getJobCron());
        return ApiResponse.ok(guide);
    }
}

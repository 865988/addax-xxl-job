package com.addax.executor.xxljob;

import com.addax.executor.entity.JobLog;
import com.addax.executor.service.AddaxExecutionService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Standard XXL-JOB Bean Handler invoked by external xxl-job-admin.
 * Supports executorParam as either plain integer jobId (e.g. "12")
 * or JSON payload: {"jobId": 12, "replaceParam": "-DbizDate=2026-12-01", "jvmParam": "-Xms1G -Xmx2G"}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AddaxXxlJobHandler {

    private final AddaxExecutionService addaxExecutionService;
    private final ObjectMapper objectMapper;

    @XxlJob("addaxJobHandler")
    public void addaxJobHandler() {
        String param = XxlJobHelper.getJobParam();
        if (param == null || param.isBlank()) {
            String msg = "XXL-JOB 调度参数为空，请传入任务 ID（如 1）或 JSON（如 {\"jobId\":1}）";
            XxlJobHelper.log(msg);
            XxlJobHelper.handleFail(msg);
            return;
        }

        Integer jobId;
        String replaceParam = null;
        String jvmParam = null;

        String trimmed = param.trim();
        try {
            if (trimmed.startsWith("{")) {
                JsonNode node = objectMapper.readTree(trimmed);
                jobId = node.path("jobId").asInt(-1);
                if (node.hasNonNull("replaceParam")) {
                    replaceParam = node.path("replaceParam").asString();
                }
                if (node.hasNonNull("jvmParam")) {
                    jvmParam = node.path("jvmParam").asString();
                }
            } else {
                jobId = Integer.parseInt(trimmed);
            }
        } catch (Exception e) {
            String msg = "无法解析 XXL-JOB 执行参数: " + param + "，错误: " + e.getMessage();
            log.error(msg, e);
            XxlJobHelper.log(msg);
            XxlJobHelper.handleFail(msg);
            return;
        }

        if (jobId == null || jobId <= 0) {
            String msg = "无效的 jobId 参数: " + param;
            XxlJobHelper.log(msg);
            XxlJobHelper.handleFail(msg);
            return;
        }

        XxlJobHelper.log("收到 XXL-JOB 调度请求, jobId={}, param={}", jobId, param);
        try {
            JobLog result = addaxExecutionService.executeJob(
                    jobId,
                    "XXL-JOB",
                    param,
                    replaceParam,
                    jvmParam,
                    XxlJobHelper::log
            );
            if (Integer.valueOf(200).equals(result.getHandleCode())) {
                XxlJobHelper.handleSuccess("Addax 执行成功, logId=" + result.getId() + ", pid=" + result.getProcessId());
            } else {
                XxlJobHelper.handleFail("Addax 执行失败, logId=" + result.getId() + ", 请查看日志详情");
            }
        } catch (Exception e) {
            log.error("XXL-JOB addaxJobHandler failed for jobId={}", jobId, e);
            XxlJobHelper.log("执行器发生未预期异常: " + e.getMessage());
            XxlJobHelper.handleFail("执行异常: " + e.getMessage());
        }
    }
}

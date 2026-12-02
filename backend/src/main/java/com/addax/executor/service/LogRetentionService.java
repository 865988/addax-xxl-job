package com.addax.executor.service;

import com.addax.executor.addax.AddaxProperties;
import com.addax.executor.common.PageResult;
import com.addax.executor.entity.JobInfo;
import com.addax.executor.entity.JobLog;
import com.addax.executor.mapper.JobInfoMapper;
import com.addax.executor.mapper.JobLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

/**
 * Manages execution logs in job_log and on-disk Addax log files with a configurable
 * retention policy (40 days by default), matching Logback and XXL-JOB log retention.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LogRetentionService {

    private final JobLogMapper jobLogMapper;
    private final JobInfoMapper jobInfoMapper;
    private final AddaxProperties addaxProperties;
    private final ProjectPermissionService permissionService;

    @Value("${app.log.retention-days:40}")
    private int retentionDays;

    private final AtomicReference<LocalDateTime> lastCleanupTime = new AtomicReference<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CleanupSummary {
        private int retentionDays;
        private int deletedDbLogs;
        private int deletedFiles;
        private LocalDateTime executedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RetentionPolicyInfo {
        private int retentionDays;
        private String addaxLogDir;
        private String appLogDir;
        private long totalDbLogs;
        private long expiredDbLogs;
        private LocalDateTime lastCleanupTime;
    }

    public PageResult<JobLog> pageLogs(int page, int size, Integer jobId, Integer handleCode, String source) {
        Set<Integer> allowedProjects = permissionService.allowedProjectIds();
        List<Integer> allowedJobIds = null;
        if (allowedProjects != null) {
            if (allowedProjects.isEmpty()) {
                return new PageResult<>(Collections.emptyList(), 0, page, size);
            }
            allowedJobIds = jobInfoMapper.selectList(new LambdaQueryWrapper<JobInfo>()
                            .select(JobInfo::getId)
                            .in(JobInfo::getProjectId, allowedProjects))
                    .stream().map(JobInfo::getId).toList();
            if (allowedJobIds.isEmpty()) {
                return new PageResult<>(Collections.emptyList(), 0, page, size);
            }
        }

        LambdaQueryWrapper<JobLog> qw = new LambdaQueryWrapper<>();
        if (allowedJobIds != null) {
            qw.in(JobLog::getJobId, allowedJobIds);
        }
        if (jobId != null) {
            qw.eq(JobLog::getJobId, jobId);
        }
        if (handleCode != null) {
            qw.eq(JobLog::getHandleCode, handleCode);
        }
        if (source != null && !source.isBlank()) {
            qw.likeRight(JobLog::getExecutorAddress, source.trim());
        }
        qw.orderByDesc(JobLog::getId);
        Page<JobLog> result = jobLogMapper.selectPage(new Page<>(page, size), qw);
        return PageResult.of(result);
    }

    public JobLog getLogById(Long id) {
        return jobLogMapper.selectById(id);
    }

    public RetentionPolicyInfo getPolicyInfo() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(Math.max(retentionDays, 1));
        long total = jobLogMapper.selectCount(null);
        long expired = jobLogMapper.selectCount(new LambdaQueryWrapper<JobLog>().lt(JobLog::getTriggerTime, cutoff));
        return RetentionPolicyInfo.builder()
                .retentionDays(retentionDays)
                .addaxLogDir(Paths.get(addaxProperties.getLogDir()).toAbsolutePath().toString())
                .appLogDir(Paths.get("./logs").toAbsolutePath().toString())
                .totalDbLogs(total)
                .expiredDbLogs(expired)
                .lastCleanupTime(lastCleanupTime.get())
                .build();
    }

    @Scheduled(cron = "${app.log.cleanup-cron:0 30 2 * * ?}")
    public void scheduledCleanup() {
        CleanupSummary summary = cleanupExpiredLogs(retentionDays);
        log.info("Scheduled {}-day log retention cleanup completed: deletedDbLogs={}, deletedFiles={}",
                summary.getRetentionDays(), summary.getDeletedDbLogs(), summary.getDeletedFiles());
    }

    public CleanupSummary cleanupExpiredLogs(Integer customDays) {
        int days = (customDays != null && customDays > 0) ? customDays : retentionDays;
        LocalDateTime dbCutoff = LocalDateTime.now().minusDays(days);
        int deletedDb = jobLogMapper.delete(new LambdaQueryWrapper<JobLog>().lt(JobLog::getTriggerTime, dbCutoff));

        int deletedFiles = cleanupDirectory(Paths.get(addaxProperties.getLogDir()), days);
        LocalDateTime now = LocalDateTime.now();
        lastCleanupTime.set(now);

        return CleanupSummary.builder()
                .retentionDays(days)
                .deletedDbLogs(deletedDb)
                .deletedFiles(deletedFiles)
                .executedAt(now)
                .build();
    }

    private int cleanupDirectory(Path dir, int days) {
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        Instant cutoff = Instant.now().minus(days, ChronoUnit.DAYS);
        int count = 0;
        try (Stream<Path> stream = Files.list(dir)) {
            for (Path path : stream.toList()) {
                if (Files.isRegularFile(path) && path.getFileName().toString().endsWith(".log")) {
                    if (Files.getLastModifiedTime(path).toInstant().isBefore(cutoff)) {
                        if (Files.deleteIfExists(path)) {
                            count++;
                        }
                    }
                }
            }
        } catch (IOException e) {
            log.error("Failed to clean up expired Addax log files in {}", dir, e);
        }
        return count;
    }
}

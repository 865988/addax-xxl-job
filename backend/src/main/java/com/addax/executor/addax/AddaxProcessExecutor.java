package com.addax.executor.addax;

import com.addax.executor.entity.JobInfo;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Executes Addax CLI (bin/addax.sh) with temp JSON lifecycle management,
 * dedicated 40-day-retained execution log files, real-time log streaming,
 * timeout enforcement, and clean subprocess termination on interruption.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AddaxProcessExecutor {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AddaxProperties addaxProperties;
    private final AddaxJsonGeneratorService jsonGeneratorService;

    @Data
    @Builder
    @AllArgsConstructor
    public static class ExecutionOutcome {
        private boolean success;
        private int exitCode;
        private String processId;
        private String commandSummary;
        private String logFilePath;
        private String fullLog;
    }

    public ExecutionOutcome execute(
            JobInfo jobInfo,
            Long jobLogId,
            String overrideReplaceParam,
            String overrideJvmParam,
            Consumer<String> realtimeLogger) {
        StringBuilder buffer = new StringBuilder();
        Path logFile = prepareLogFile(jobInfo.getId(), jobLogId);
        Path tempJsonFile = null;

        Consumer<String> emit = line -> {
            String stamped = "[" + LocalDateTime.now().format(DATETIME_FMT) + "] " + line;
            buffer.append(stamped).append('\n');
            appendToLogFile(logFile, stamped);
            if (realtimeLogger != null) {
                realtimeLogger.accept(line);
            }
        };

        try {
            String formattedJson = jsonGeneratorService.validateAndFormatJson(jobInfo.getJobJson());
            String effectiveReplaceParam = (overrideReplaceParam != null && !overrideReplaceParam.isBlank())
                    ? overrideReplaceParam.trim()
                    : (jobInfo.getReplaceParam() == null ? "" : jobInfo.getReplaceParam().trim());
            String effectiveJvmParam = (overrideJvmParam != null && !overrideJvmParam.isBlank())
                    ? overrideJvmParam.trim()
                    : (jobInfo.getJvmParam() != null && !jobInfo.getJvmParam().isBlank()
                    ? jobInfo.getJvmParam().trim()
                    : addaxProperties.getDefaultJvmParam());

            String resolvedJson = resolveVariables(formattedJson, jobInfo, effectiveReplaceParam);
            tempJsonFile = writeTempJobFile(jobInfo.getId(), resolvedJson);

            Path addaxScript = resolveAddaxScript();
            List<String> command = buildCommand(addaxScript, effectiveJvmParam, effectiveReplaceParam, tempJsonFile);
            String commandSummary = String.join(" ", command);

            emit.accept("========== Addax Task Execution Start ==========");
            emit.accept("Job ID: " + jobInfo.getId() + " | Name: " + jobInfo.getJobDesc());
            emit.accept("Log File: " + logFile.toAbsolutePath());
            emit.accept("Command: " + commandSummary);

            if (!Files.isRegularFile(addaxScript)) {
                if (addaxProperties.isMockWhenMissing()) {
                    return runMockExecution(jobInfo, resolvedJson, commandSummary, logFile, emit, buffer);
                }
                String err = "未找到 Addax 执行脚本: " + addaxScript.toAbsolutePath()
                        + "，请检查 addax.home 或 addax.bin-script 配置";
                emit.accept("ERROR: " + err);
                log.error("Addax script missing for job {}: {}", jobInfo.getId(), err);
                return ExecutionOutcome.builder()
                        .success(false)
                        .exitCode(-1)
                        .commandSummary(commandSummary)
                        .logFilePath(logFile.toAbsolutePath().toString())
                        .fullLog(buffer.toString())
                        .build();
            }

            ProcessBuilder pb = new ProcessBuilder(command);
            pb.redirectErrorStream(true);
            Process process = pb.start();
            String pid = String.valueOf(process.pid());
            emit.accept("Addax Process Started, PID=" + pid);

            Thread readerThread = Thread.ofVirtual().start(() -> {
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        emit.accept(line);
                    }
                } catch (IOException e) {
                    emit.accept("WARN: 读取 Addax 输出流异常: " + e.getMessage());
                }
            });

            int timeoutMinutes = (jobInfo.getExecutorTimeout() != null && jobInfo.getExecutorTimeout() > 0)
                    ? jobInfo.getExecutorTimeout()
                    : addaxProperties.getDefaultTimeoutMinutes();
            long deadline = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(timeoutMinutes);

            boolean finished = false;
            while (!finished) {
                if (Thread.currentThread().isInterrupted()) {
                    emit.accept("WARN: 收到调度中断信号，正在强制终止 Addax 进程 PID=" + pid);
                    destroyTree(process);
                    Thread.currentThread().interrupt();
                    return ExecutionOutcome.builder()
                            .success(false)
                            .exitCode(130)
                            .processId(pid)
                            .commandSummary(commandSummary)
                            .logFilePath(logFile.toAbsolutePath().toString())
                            .fullLog(buffer.toString())
                            .build();
                }
                if (System.currentTimeMillis() > deadline) {
                    emit.accept("ERROR: 任务执行超时 (" + timeoutMinutes + " 分钟)，正在终止进程 PID=" + pid);
                    destroyTree(process);
                    return ExecutionOutcome.builder()
                            .success(false)
                            .exitCode(124)
                            .processId(pid)
                            .commandSummary(commandSummary)
                            .logFilePath(logFile.toAbsolutePath().toString())
                            .fullLog(buffer.toString())
                            .build();
                }
                finished = process.waitFor(500, TimeUnit.MILLISECONDS);
            }

            readerThread.join(5000);
            int exitCode = process.exitValue();
            boolean success = exitCode == 0;
            emit.accept("========== Addax Task Finished (exitCode=" + exitCode + ") ==========");
            if (!success) {
                log.error("Addax job {} failed with exitCode={}, logFile={}", jobInfo.getId(), exitCode, logFile);
            }
            return ExecutionOutcome.builder()
                    .success(success)
                    .exitCode(exitCode)
                    .processId(pid)
                    .commandSummary(commandSummary)
                    .logFilePath(logFile.toAbsolutePath().toString())
                    .fullLog(buffer.toString())
                    .build();
        } catch (Exception e) {
            log.error("Addax execution error for job {}", jobInfo.getId(), e);
            emit.accept("ERROR: 执行异常 - " + e.getMessage());
            return ExecutionOutcome.builder()
                    .success(false)
                    .exitCode(-1)
                    .commandSummary("addax execution error")
                    .logFilePath(logFile != null ? logFile.toAbsolutePath().toString() : "")
                    .fullLog(buffer.toString())
                    .build();
        } finally {
            if (tempJsonFile != null) {
                try {
                    Files.deleteIfExists(tempJsonFile);
                } catch (IOException ex) {
                    log.warn("Failed to delete temp Addax job file {}", tempJsonFile, ex);
                }
            }
        }
    }

    private ExecutionOutcome runMockExecution(
            JobInfo jobInfo,
            String resolvedJson,
            String commandSummary,
            Path logFile,
            Consumer<String> emit,
            StringBuilder buffer) {
        String[] plugins = jsonGeneratorService.extractPlugins(resolvedJson);
        emit.accept("[MOCK MODE] 未检测到本地 Addax 安装脚本，已启用开发/验证模拟执行模式 (addax.mock-when-missing=true)");
        emit.accept("[MOCK MODE] JSON 语法与插件结构校验通过: " + plugins[0] + " -> " + plugins[1]);
        emit.accept("[MOCK MODE] 模拟读取与写入通道初始化完成，无脏数据错误");
        emit.accept("========== Addax Mock Task Finished (exitCode=0) ==========");
        return ExecutionOutcome.builder()
                .success(true)
                .exitCode(0)
                .processId("MOCK-" + ProcessHandle.current().pid())
                .commandSummary(commandSummary)
                .logFilePath(logFile.toAbsolutePath().toString())
                .fullLog(buffer.toString())
                .build();
    }

    private Path resolveAddaxScript() {
        if (addaxProperties.getBinScript() != null && !addaxProperties.getBinScript().isBlank()) {
            return Paths.get(addaxProperties.getBinScript().trim());
        }
        return Paths.get(addaxProperties.getHome(), "bin", "addax.sh");
    }

    private List<String> buildCommand(Path addaxScript, String jvmParam, String replaceParam, Path tempJsonFile) {
        List<String> cmd = new ArrayList<>();
        cmd.add(addaxScript.toAbsolutePath().toString());
        if (jvmParam != null && !jvmParam.isBlank()) {
            cmd.add("-j");
            cmd.add(jvmParam);
        }
        if (replaceParam != null && !replaceParam.isBlank()) {
            cmd.add("-p");
            cmd.add(replaceParam);
        }
        Path logDir = Paths.get(addaxProperties.getLogDir()).toAbsolutePath();
        cmd.add("-l");
        cmd.add(logDir.toString());
        cmd.add(tempJsonFile.toAbsolutePath().toString());
        return cmd;
    }

    String resolveVariables(String json, JobInfo jobInfo, String replaceParam) {
        String result = json
                .replace("${current_date}", LocalDate.now().toString())
                .replace("${current_time}", LocalDateTime.now().format(DATETIME_FMT));
        if (jobInfo.getIncStartId() != null) {
            result = result.replace("${inc_start_id}", jobInfo.getIncStartId());
        }
        if (jobInfo.getIncStartTime() != null) {
            DateTimeFormatter fmt = (jobInfo.getReplaceParamType() != null && !jobInfo.getReplaceParamType().isBlank())
                    ? DateTimeFormatter.ofPattern(jobInfo.getReplaceParamType())
                    : DATETIME_FMT;
            result = result.replace("${inc_start_time}", jobInfo.getIncStartTime().format(fmt));
        }
        if (replaceParam != null && !replaceParam.isBlank()) {
            for (String token : replaceParam.split("\\s+")) {
                if (token.startsWith("-D") && token.contains("=")) {
                    int idx = token.indexOf('=');
                    String k = token.substring(2, idx);
                    String v = token.substring(idx + 1).replaceAll("^['\"]|['\"]$", "");
                    result = result.replace("${" + k + "}", v);
                }
            }
        }
        return result;
    }

    private Path writeTempJobFile(Integer jobId, String json) throws IOException {
        Path dir = Paths.get(addaxProperties.getTempDir());
        Files.createDirectories(dir);
        Path file = dir.resolve("job_" + jobId + "_" + UUID.randomUUID().toString().substring(0, 8) + ".json");
        Files.writeString(file, json, StandardCharsets.UTF_8);
        return file;
    }

    private Path prepareLogFile(Integer jobId, Long jobLogId) {
        try {
            Path dir = Paths.get(addaxProperties.getLogDir());
            Files.createDirectories(dir);
            String filename = String.format("addax_job_%d_log_%d_%s.log",
                    jobId == null ? 0 : jobId,
                    jobLogId == null ? 0 : jobLogId,
                    LocalDateTime.now().format(TS_FMT));
            return dir.resolve(filename);
        } catch (IOException e) {
            log.error("Failed to create Addax log directory", e);
            return Paths.get(System.getProperty("java.io.tmpdir"), "addax_fallback.log");
        }
    }

    private void appendToLogFile(Path logFile, String line) {
        if (logFile == null) {
            return;
        }
        try (BufferedWriter writer = Files.newBufferedWriter(
                logFile, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            writer.write(line);
            writer.newLine();
        } catch (IOException e) {
            log.warn("Failed to append to Addax log file {}", logFile, e);
        }
    }

    private void destroyTree(Process process) {
        try {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
        } catch (Exception e) {
            log.warn("Error destroying Addax process tree", e);
        }
    }
}

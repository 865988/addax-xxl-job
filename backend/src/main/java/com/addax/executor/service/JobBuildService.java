package com.addax.executor.service;

import com.addax.executor.addax.AddaxJsonGeneratorService;
import com.addax.executor.common.BusinessException;
import com.addax.executor.dto.BatchBuildRequest;
import com.addax.executor.dto.BatchBuildResult;
import com.addax.executor.dto.ColumnMetaDto;
import com.addax.executor.dto.SingleBuildRequest;
import com.addax.executor.entity.JobInfo;
import com.addax.executor.entity.JobJdbcDatasource;
import com.addax.executor.entity.JobTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobBuildService {

    private final DatasourceService datasourceService;
    private final JobTemplateService templateService;
    private final JobInfoService jobInfoService;
    private final AddaxJsonGeneratorService jsonGeneratorService;
    private final ObjectMapper objectMapper;

    public String previewSingle(SingleBuildRequest request) {
        JobJdbcDatasource readerDs = datasourceService.getByIdRaw(request.getReaderDatasourceId());
        JobJdbcDatasource writerDs = datasourceService.getByIdRaw(request.getWriterDatasourceId());
        applyTemplateDefaultsIfNeeded(request);
        return jsonGeneratorService.generateJobJson(readerDs, writerDs, request);
    }

    @Transactional(rollbackFor = Exception.class)
    public JobInfo buildAndSaveSingle(SingleBuildRequest request) {
        if (request.getProjectId() == null) {
            throw new BusinessException("保存任务时必须选择所属项目");
        }
        JobJdbcDatasource readerDs = datasourceService.getByIdRaw(request.getReaderDatasourceId());
        JobJdbcDatasource writerDs = datasourceService.getByIdRaw(request.getWriterDatasourceId());
        JobTemplate template = applyTemplateDefaultsIfNeeded(request);

        String jobJson = (request.getCustomJobJson() != null && !request.getCustomJobJson().isBlank())
                ? jsonGeneratorService.validateAndFormatJson(request.getCustomJobJson())
                : jsonGeneratorService.generateJobJson(readerDs, writerDs, request);

        JobInfo info = buildJobInfoEntity(request, readerDs, writerDs, template, jobJson);
        return jobInfoService.create(info);
    }

    public BatchBuildResult previewBatch(BatchBuildRequest request) {
        return executeBatch(request, false);
    }

    @Transactional(rollbackFor = Exception.class)
    public BatchBuildResult buildAndSaveBatch(BatchBuildRequest request) {
        return executeBatch(request, true);
    }

    private BatchBuildResult executeBatch(BatchBuildRequest request, boolean persist) {
        JobJdbcDatasource readerDs = datasourceService.getByIdRaw(request.getReaderDatasourceId());
        JobJdbcDatasource writerDs = datasourceService.getByIdRaw(request.getWriterDatasourceId());
        JobTemplate template = request.getTemplateId() != null ? templateService.getById(request.getTemplateId()) : null;

        List<BatchBuildResult.ItemResult> items = new ArrayList<>();
        int successCount = 0;
        int failCount = 0;

        for (BatchBuildRequest.BatchTableMapping mapping : request.getTableMappings()) {
            String rTable = mapping.getReaderTable() == null ? "" : mapping.getReaderTable().trim();
            String wTable = (mapping.getWriterTable() == null || mapping.getWriterTable().isBlank())
                    ? rTable : mapping.getWriterTable().trim();
            String desc = resolveBatchJobDesc(request, mapping, readerDs, writerDs, rTable, wTable);

            try {
                if (rTable.isBlank()) {
                    throw new BusinessException("源表名不能为空");
                }
                SingleBuildRequest single = toSingleRequest(request, mapping, template, rTable, wTable, desc);
                String jobJson = jsonGeneratorService.generateJobJson(readerDs, writerDs, single);

                Integer savedId = null;
                if (persist) {
                    JobInfo saved = jobInfoService.create(buildJobInfoEntity(single, readerDs, writerDs, template, jobJson));
                    savedId = saved.getId();
                }

                successCount++;
                items.add(BatchBuildResult.ItemResult.builder()
                        .jobId(savedId)
                        .jobDesc(desc)
                        .readerTable(rTable)
                        .writerTable(wTable)
                        .success(true)
                        .message(persist ? "构建并入库成功" : "预览生成成功")
                        .jobJson(jobJson)
                        .build());
            } catch (Exception e) {
                failCount++;
                log.warn("Batch build failed for table {} -> {}: {}", rTable, wTable, e.getMessage());
                items.add(BatchBuildResult.ItemResult.builder()
                        .jobDesc(desc)
                        .readerTable(rTable)
                        .writerTable(wTable)
                        .success(false)
                        .message(e.getMessage())
                        .build());
            }
        }

        return BatchBuildResult.builder()
                .total(items.size())
                .successCount(successCount)
                .failCount(failCount)
                .items(items)
                .build();
    }

    private SingleBuildRequest toSingleRequest(
            BatchBuildRequest batch,
            BatchBuildRequest.BatchTableMapping mapping,
            JobTemplate template,
            String readerTable,
            String writerTable,
            String desc) {
        SingleBuildRequest req = new SingleBuildRequest();
        req.setProjectId(batch.getProjectId());
        req.setTemplateId(batch.getTemplateId());
        req.setReaderDatasourceId(batch.getReaderDatasourceId());
        req.setReaderSchema(batch.getReaderSchema());
        req.setReaderTable(readerTable);
        req.setWriterDatasourceId(batch.getWriterDatasourceId());
        req.setWriterSchema(batch.getWriterSchema());
        req.setWriterTable(writerTable);

        List<String> readerCols = mapping.getReaderColumns();
        if ((readerCols == null || readerCols.isEmpty()) && Boolean.TRUE.equals(batch.getAutoFetchColumns())) {
            try {
                List<ColumnMetaDto> metas = datasourceService.listColumns(batch.getReaderDatasourceId(), batch.getReaderSchema(), readerTable);
                if (!metas.isEmpty()) {
                    readerCols = metas.stream().map(ColumnMetaDto::getName).toList();
                }
            } catch (Exception ignored) {
                // Fallback to wildcard "*" when target DB is unreachable during offline batch drafting
            }
        }
        List<String> finalReaderCols = (readerCols == null || readerCols.isEmpty()) ? List.of("*") : readerCols;
        List<String> finalWriterCols = (mapping.getWriterColumns() == null || mapping.getWriterColumns().isEmpty())
                ? finalReaderCols : mapping.getWriterColumns();

        req.setReaderColumns(finalReaderCols);
        req.setWriterColumns(finalWriterCols);
        req.setSplitPk(mapping.getSplitPk());
        req.setWhere(mapping.getWhere());
        req.setWriteMode(batch.getWriteMode());
        req.setBatchSize(batch.getBatchSize());
        req.setFetchSize(batch.getFetchSize());
        req.setChannel(batch.getChannel());
        req.setByteSpeed(batch.getByteSpeed());
        req.setErrorRecordLimit(batch.getErrorRecordLimit());
        req.setErrorPercentageLimit(batch.getErrorPercentageLimit());
        req.setJvmParam(batch.getJvmParam());
        req.setReplaceParam(batch.getReplaceParam());
        req.setJobDesc(desc);

        if (batch.getPreSqlTemplate() != null && !batch.getPreSqlTemplate().isBlank()) {
            req.setWriterPreSql(List.of(batch.getPreSqlTemplate().trim()));
        }
        if (batch.getPostSqlTemplate() != null && !batch.getPostSqlTemplate().isBlank()) {
            req.setWriterPostSql(List.of(batch.getPostSqlTemplate().trim()));
        }
        applyTemplateDefaults(req, template);
        return req;
    }

    private JobTemplate applyTemplateDefaultsIfNeeded(SingleBuildRequest req) {
        if (req.getTemplateId() == null) {
            return null;
        }
        JobTemplate template = templateService.getById(req.getTemplateId());
        applyTemplateDefaults(req, template);
        return template;
    }

    private void applyTemplateDefaults(SingleBuildRequest req, JobTemplate template) {
        if (template == null) {
            return;
        }
        if ((req.getJvmParam() == null || req.getJvmParam().isBlank()) && template.getJvmParam() != null) {
            req.setJvmParam(template.getJvmParam());
        }
        if ((req.getJobCron() == null || req.getJobCron().isBlank()) && template.getJobCron() != null) {
            req.setJobCron(template.getJobCron());
        }
        if (template.getJobJson() != null && !template.getJobJson().isBlank()) {
            try {
                JsonNode setting = objectMapper.readTree(template.getJobJson()).path("job").path("setting");
                if (!setting.isMissingNode()) {
                    if (req.getChannel() == null && setting.path("speed").has("channel")) {
                        req.setChannel(setting.path("speed").path("channel").asInt(3));
                    }
                    if (req.getByteSpeed() == null && setting.path("speed").has("byte")) {
                        req.setByteSpeed(setting.path("speed").path("byte").asLong(-1L));
                    }
                }
            } catch (Exception ignored) {
                // Ignore non-standard template JSON
            }
        }
    }

    private JobInfo buildJobInfoEntity(
            SingleBuildRequest req,
            JobJdbcDatasource readerDs,
            JobJdbcDatasource writerDs,
            JobTemplate template,
            String jobJson) {
        JobInfo info = new JobInfo();
        info.setProjectId(req.getProjectId());
        info.setDatasourceId(readerDs.getId());
        info.setReaderTable(req.getReaderTable());
        info.setJobDesc(req.getJobDesc() != null && !req.getJobDesc().isBlank()
                ? req.getJobDesc().trim()
                : String.format("%s(%s) -> %s(%s)",
                readerDs.getDatasource(),
                req.getReaderTable() != null ? req.getReaderTable() : "querySql",
                writerDs.getDatasource(),
                req.getWriterTable()));
        info.setJobJson(jobJson);
        info.setReplaceParam(req.getReplaceParam());
        info.setReplaceParamType(req.getReplaceParamType());
        info.setIncrementType(req.getIncrementType() != null ? req.getIncrementType() : 0);
        info.setPrimaryKey(req.getPrimaryKey());
        info.setIncStartId(req.getIncStartId());
        info.setIncStartTime(req.getIncStartTime());

        if (template != null) {
            info.setJobGroup(template.getJobGroup());
            info.setJobCron(req.getJobCron() != null && !req.getJobCron().isBlank() ? req.getJobCron() : template.getJobCron());
            info.setAlarmEmail(template.getAlarmEmail());
            info.setExecutorRouteStrategy(template.getExecutorRouteStrategy());
            info.setExecutorHandler(template.getExecutorHandler());
            info.setExecutorBlockStrategy(template.getExecutorBlockStrategy());
            info.setExecutorTimeout(template.getExecutorTimeout());
            info.setExecutorFailRetryCount(template.getExecutorFailRetryCount());
            info.setGlueType(template.getGlueType());
            info.setJvmParam(req.getJvmParam() != null && !req.getJvmParam().isBlank() ? req.getJvmParam() : template.getJvmParam());
        } else {
            info.setJobCron(req.getJobCron() != null && !req.getJobCron().isBlank() ? req.getJobCron() : "0 0 2 * * ?");
            info.setJvmParam(req.getJvmParam());
        }
        return info;
    }

    private String resolveBatchJobDesc(
            BatchBuildRequest batch,
            BatchBuildRequest.BatchTableMapping mapping,
            JobJdbcDatasource readerDs,
            JobJdbcDatasource writerDs,
            String rTable,
            String wTable) {
        if (mapping.getJobDesc() != null && !mapping.getJobDesc().isBlank()) {
            return mapping.getJobDesc().trim();
        }
        String prefix = (batch.getJobDescPrefix() != null && !batch.getJobDescPrefix().isBlank())
                ? batch.getJobDescPrefix().trim() + "_"
                : "";
        return prefix + readerDs.getDatasource() + "_" + rTable + "_to_" + writerDs.getDatasource() + "_" + wTable;
    }
}

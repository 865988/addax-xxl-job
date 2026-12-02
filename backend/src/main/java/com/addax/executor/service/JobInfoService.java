package com.addax.executor.service;

import com.addax.executor.addax.AddaxJsonGeneratorService;
import com.addax.executor.common.BusinessException;
import com.addax.executor.common.PageResult;
import com.addax.executor.entity.JobInfo;
import com.addax.executor.entity.JobProject;
import com.addax.executor.mapper.JobInfoMapper;
import com.addax.executor.mapper.JobProjectMapper;
import com.addax.executor.security.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class JobInfoService {

    private final JobInfoMapper jobInfoMapper;
    private final JobProjectMapper projectMapper;
    private final AddaxJsonGeneratorService jsonGeneratorService;
    private final ProjectPermissionService permissionService;

    public PageResult<JobInfo> page(int page, int size, Integer projectId, String keyword, Integer lastHandleCode) {
        Set<Integer> allowed = permissionService.allowedProjectIds();
        if (allowed != null) {
            if (allowed.isEmpty()) {
                return new PageResult<>(Collections.emptyList(), 0, page, size);
            }
            if (projectId != null && !allowed.contains(projectId)) {
                return new PageResult<>(Collections.emptyList(), 0, page, size);
            }
        }

        LambdaQueryWrapper<JobInfo> qw = new LambdaQueryWrapper<>();
        if (allowed != null) {
            qw.in(JobInfo::getProjectId, allowed);
        }
        if (projectId != null) {
            qw.eq(JobInfo::getProjectId, projectId);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(JobInfo::getJobDesc, keyword.trim())
                    .or().like(JobInfo::getReaderTable, keyword.trim()));
        }
        if (lastHandleCode != null) {
            qw.eq(JobInfo::getLastHandleCode, lastHandleCode);
        }
        qw.orderByDesc(JobInfo::getId);
        Page<JobInfo> result = jobInfoMapper.selectPage(new Page<>(page, size), qw);
        enrich(result.getRecords());
        return PageResult.of(result);
    }

    public JobInfo getById(Integer id) {
        JobInfo job = jobInfoMapper.selectById(id);
        if (job == null) {
            throw new BusinessException(404, "任务不存在: ID=" + id);
        }
        if (job.getProjectId() != null) {
            permissionService.assertCanAccessProject(job.getProjectId());
        }
        enrich(List.of(job));
        return job;
    }

    public JobInfo create(JobInfo input) {
        if (input.getJobDesc() == null || input.getJobDesc().isBlank()) {
            throw new BusinessException("任务名称不能为空");
        }
        if (input.getProjectId() == null) {
            throw new BusinessException("必须为任务指定所属项目");
        }
        permissionService.assertCanAccessProject(input.getProjectId());
        JobProject project = projectMapper.selectById(input.getProjectId());
        if (project == null || !Integer.valueOf(1).equals(project.getFlag())) {
            throw new BusinessException("所选项目不存在或已停用");
        }
        String formattedJson = jsonGeneratorService.validateAndFormatJson(input.getJobJson());

        JobInfo entity = new JobInfo();
        entity.setJobGroup(input.getJobGroup() != null ? input.getJobGroup() : 1);
        entity.setJobCron(defaultStr(input.getJobCron(), "0 0 2 * * ?"));
        entity.setJobDesc(input.getJobDesc().trim());
        entity.setProjectId(input.getProjectId());
        entity.setUserId(SecurityUtils.currentUserId());
        entity.setAlarmEmail(input.getAlarmEmail());
        entity.setExecutorRouteStrategy(defaultStr(input.getExecutorRouteStrategy(), "FIRST"));
        entity.setExecutorHandler(defaultStr(input.getExecutorHandler(), "addaxJobHandler"));
        entity.setExecutorParam(input.getExecutorParam());
        entity.setExecutorBlockStrategy(defaultStr(input.getExecutorBlockStrategy(), "SERIAL_EXECUTION"));
        entity.setExecutorTimeout(input.getExecutorTimeout() != null ? input.getExecutorTimeout() : 30);
        entity.setExecutorFailRetryCount(input.getExecutorFailRetryCount() != null ? input.getExecutorFailRetryCount() : 0);
        entity.setGlueType(defaultStr(input.getGlueType(), "BEAN"));
        entity.setChildJobid(input.getChildJobid());
        entity.setTriggerStatus(0);
        entity.setTriggerLastTime(0L);
        entity.setTriggerNextTime(0L);
        entity.setJobJson(formattedJson);
        entity.setReplaceParam(input.getReplaceParam());
        entity.setJvmParam(defaultStr(input.getJvmParam(), "-Xms1G -Xmx2G"));
        entity.setIncStartTime(input.getIncStartTime());
        entity.setPartitionInfo(input.getPartitionInfo());
        entity.setLastHandleCode(0);
        entity.setReplaceParamType(input.getReplaceParamType());
        entity.setReaderTable(input.getReaderTable());
        entity.setPrimaryKey(input.getPrimaryKey());
        entity.setIncStartId(input.getIncStartId());
        entity.setIncrementType(input.getIncrementType() != null ? input.getIncrementType() : 0);
        entity.setDatasourceId(input.getDatasourceId());
        entity.setAddTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        jobInfoMapper.insert(entity);
        enrich(List.of(entity));
        return entity;
    }

    public JobInfo update(Integer id, JobInfo input) {
        JobInfo existing = jobInfoMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "任务不存在: ID=" + id);
        }
        if (existing.getProjectId() != null) {
            permissionService.assertCanAccessProject(existing.getProjectId());
        }
        if (input.getProjectId() != null) {
            permissionService.assertCanAccessProject(input.getProjectId());
            JobProject targetProject = projectMapper.selectById(input.getProjectId());
            if (targetProject == null || !Integer.valueOf(1).equals(targetProject.getFlag())) {
                throw new BusinessException("目标项目不存在或已停用");
            }
            existing.setProjectId(input.getProjectId());
        }
        if (input.getJobJson() != null && !input.getJobJson().isBlank()) {
            existing.setJobJson(jsonGeneratorService.validateAndFormatJson(input.getJobJson()));
        }
        if (input.getJobDesc() != null && !input.getJobDesc().isBlank()) {
            existing.setJobDesc(input.getJobDesc().trim());
        }
        if (input.getJobCron() != null && !input.getJobCron().isBlank()) {
            existing.setJobCron(input.getJobCron());
        }
        existing.setAlarmEmail(input.getAlarmEmail());
        existing.setExecutorHandler(defaultStr(input.getExecutorHandler(), "addaxJobHandler"));
        existing.setExecutorParam(input.getExecutorParam());
        if (input.getExecutorTimeout() != null) {
            existing.setExecutorTimeout(input.getExecutorTimeout());
        }
        if (input.getExecutorFailRetryCount() != null) {
            existing.setExecutorFailRetryCount(input.getExecutorFailRetryCount());
        }
        existing.setReplaceParam(input.getReplaceParam());
        existing.setJvmParam(input.getJvmParam());
        existing.setReplaceParamType(input.getReplaceParamType());
        existing.setReaderTable(input.getReaderTable());
        existing.setPrimaryKey(input.getPrimaryKey());
        existing.setIncStartId(input.getIncStartId());
        existing.setIncStartTime(input.getIncStartTime());
        if (input.getIncrementType() != null) {
            existing.setIncrementType(input.getIncrementType());
        }
        if (input.getDatasourceId() != null) {
            existing.setDatasourceId(input.getDatasourceId());
        }
        existing.setUserId(SecurityUtils.currentUserId());
        existing.setUpdateTime(LocalDateTime.now());
        jobInfoMapper.updateById(existing);
        enrich(List.of(existing));
        return existing;
    }

    public int batchChangeProject(List<Integer> jobIds, Integer targetProjectId) {
        if (jobIds == null || jobIds.isEmpty()) {
            throw new BusinessException("请选择需要调整项目的任务");
        }
        permissionService.assertCanAccessProject(targetProjectId);
        JobProject target = projectMapper.selectById(targetProjectId);
        if (target == null || !Integer.valueOf(1).equals(target.getFlag())) {
            throw new BusinessException("目标项目不存在或已停用");
        }
        int updated = 0;
        for (Integer id : jobIds) {
            JobInfo job = jobInfoMapper.selectById(id);
            if (job == null) continue;
            if (job.getProjectId() != null) {
                permissionService.assertCanAccessProject(job.getProjectId());
            }
            job.setProjectId(targetProjectId);
            job.setUserId(SecurityUtils.currentUserId());
            job.setUpdateTime(LocalDateTime.now());
            jobInfoMapper.updateById(job);
            updated++;
        }
        return updated;
    }

    public JobInfo cloneJob(Integer id) {
        JobInfo source = getById(id);
        source.setId(null);
        source.setJobDesc(source.getJobDesc() + " (副本)");
        source.setLastHandleCode(0);
        return create(source);
    }

    public void delete(Integer id) {
        JobInfo existing = getById(id);
        jobInfoMapper.deleteById(existing.getId());
    }

    public void batchDelete(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("请选择需要删除的任务");
        }
        for (Integer id : ids) {
            JobInfo job = jobInfoMapper.selectById(id);
            if (job != null && job.getProjectId() != null) {
                permissionService.assertCanAccessProject(job.getProjectId());
            }
        }
        jobInfoMapper.deleteByIds(ids);
    }

    private void enrich(List<JobInfo> jobs) {
        if (jobs == null || jobs.isEmpty()) {
            return;
        }
        Map<Integer, String> projectNames = projectMapper.selectList(null).stream()
                .collect(Collectors.toMap(JobProject::getId, JobProject::getName, (a, b) -> a));
        for (JobInfo j : jobs) {
            j.setProjectName(projectNames.getOrDefault(j.getProjectId(), "-"));
            String[] plugins = jsonGeneratorService.extractPlugins(j.getJobJson());
            j.setReaderPlugin(plugins[0]);
            j.setWriterPlugin(plugins[1]);
        }
    }

    private String defaultStr(String value, String fallback) {
        return (value != null && !value.isBlank()) ? value.trim() : fallback;
    }
}

package com.addax.executor.service;

import com.addax.executor.common.BusinessException;
import com.addax.executor.common.PageResult;
import com.addax.executor.entity.JobProject;
import com.addax.executor.entity.JobTemplate;
import com.addax.executor.mapper.JobProjectMapper;
import com.addax.executor.mapper.JobTemplateMapper;
import com.addax.executor.security.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class JobTemplateService {

    private final JobTemplateMapper templateMapper;
    private final JobProjectMapper projectMapper;
    private final ObjectMapper objectMapper;

    public PageResult<JobTemplate> page(int page, int size, Integer projectId, String keyword) {
        LambdaQueryWrapper<JobTemplate> qw = new LambdaQueryWrapper<>();
        if (projectId != null) {
            qw.eq(JobTemplate::getProjectId, projectId);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.like(JobTemplate::getJobDesc, keyword.trim());
        }
        qw.orderByDesc(JobTemplate::getId);
        Page<JobTemplate> result = templateMapper.selectPage(new Page<>(page, size), qw);
        enrich(result.getRecords());
        return PageResult.of(result);
    }

    public List<JobTemplate> listAll(Integer projectId) {
        LambdaQueryWrapper<JobTemplate> qw = new LambdaQueryWrapper<>();
        if (projectId != null) {
            qw.eq(JobTemplate::getProjectId, projectId);
        }
        qw.orderByDesc(JobTemplate::getId);
        List<JobTemplate> list = templateMapper.selectList(qw);
        enrich(list);
        return list;
    }

    public JobTemplate getById(Integer id) {
        JobTemplate tpl = templateMapper.selectById(id);
        if (tpl == null) {
            throw new BusinessException(404, "任务模板不存在: ID=" + id);
        }
        enrich(List.of(tpl));
        return tpl;
    }

    public JobTemplate create(JobTemplate input) {
        if (input.getJobDesc() == null || input.getJobDesc().isBlank()) {
            throw new BusinessException("模板名称不能为空");
        }
        validateOptionalJson(input.getJobJson());

        JobTemplate entity = new JobTemplate();
        entity.setJobGroup(input.getJobGroup() != null ? input.getJobGroup() : 1);
        entity.setJobCron(input.getJobCron() != null && !input.getJobCron().isBlank() ? input.getJobCron() : "0 0 2 * * ?");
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
        entity.setJobJson(input.getJobJson());
        entity.setJvmParam(defaultStr(input.getJvmParam(), "-Xms1G -Xmx2G"));
        entity.setTriggerLastTime(0L);
        entity.setTriggerNextTime(0L);
        entity.setAddTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        templateMapper.insert(entity);
        enrich(List.of(entity));
        return entity;
    }

    public JobTemplate update(Integer id, JobTemplate input) {
        JobTemplate existing = getById(id);
        validateOptionalJson(input.getJobJson());
        if (input.getJobDesc() != null && !input.getJobDesc().isBlank()) {
            existing.setJobDesc(input.getJobDesc().trim());
        }
        if (input.getJobCron() != null && !input.getJobCron().isBlank()) {
            existing.setJobCron(input.getJobCron());
        }
        existing.setProjectId(input.getProjectId());
        existing.setAlarmEmail(input.getAlarmEmail());
        existing.setExecutorRouteStrategy(defaultStr(input.getExecutorRouteStrategy(), existing.getExecutorRouteStrategy()));
        existing.setExecutorHandler(defaultStr(input.getExecutorHandler(), "addaxJobHandler"));
        existing.setExecutorParam(input.getExecutorParam());
        existing.setExecutorBlockStrategy(defaultStr(input.getExecutorBlockStrategy(), existing.getExecutorBlockStrategy()));
        if (input.getExecutorTimeout() != null) {
            existing.setExecutorTimeout(input.getExecutorTimeout());
        }
        if (input.getExecutorFailRetryCount() != null) {
            existing.setExecutorFailRetryCount(input.getExecutorFailRetryCount());
        }
        existing.setJobJson(input.getJobJson());
        existing.setJvmParam(input.getJvmParam());
        existing.setUserId(SecurityUtils.currentUserId());
        existing.setUpdateTime(LocalDateTime.now());
        templateMapper.updateById(existing);
        enrich(List.of(existing));
        return existing;
    }

    public void delete(Integer id) {
        if (templateMapper.selectById(id) == null) {
            throw new BusinessException(404, "任务模板不存在");
        }
        templateMapper.deleteById(id);
    }

    private void validateOptionalJson(String json) {
        if (json != null && !json.isBlank()) {
            try {
                objectMapper.readTree(json);
            } catch (Exception e) {
                throw new BusinessException("模板默认 JSON 格式错误: " + e.getMessage());
            }
        }
    }

    private void enrich(List<JobTemplate> templates) {
        if (templates == null || templates.isEmpty()) {
            return;
        }
        Map<Integer, String> projectNames = projectMapper.selectList(null).stream()
                .collect(Collectors.toMap(JobProject::getId, JobProject::getName, (a, b) -> a));
        templates.forEach(t -> t.setProjectName(projectNames.getOrDefault(t.getProjectId(), "-")));
    }

    private String defaultStr(String value, String fallback) {
        return (value != null && !value.isBlank()) ? value.trim() : fallback;
    }
}

package com.addax.executor.service;

import com.addax.executor.common.BusinessException;
import com.addax.executor.common.PageResult;
import com.addax.executor.entity.JobInfo;
import com.addax.executor.entity.JobProject;
import com.addax.executor.entity.JobTemplate;
import com.addax.executor.entity.JobUser;
import com.addax.executor.mapper.JobInfoMapper;
import com.addax.executor.mapper.JobProjectMapper;
import com.addax.executor.mapper.JobTemplateMapper;
import com.addax.executor.mapper.JobUserMapper;
import com.addax.executor.security.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final JobProjectMapper projectMapper;
    private final JobInfoMapper jobInfoMapper;
    private final JobTemplateMapper templateMapper;
    private final JobUserMapper userMapper;

    public PageResult<JobProject> page(int page, int size, String keyword, Integer flag) {
        LambdaQueryWrapper<JobProject> qw = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(JobProject::getName, keyword.trim())
                    .or().like(JobProject::getDescription, keyword.trim()));
        }
        if (flag != null) {
            qw.eq(JobProject::getFlag, flag);
        } else {
            qw.eq(JobProject::getFlag, 1);
        }
        qw.orderByDesc(JobProject::getId);
        Page<JobProject> result = projectMapper.selectPage(new Page<>(page, size), qw);
        enrich(result.getRecords());
        return PageResult.of(result);
    }

    public List<JobProject> listAllActive() {
        List<JobProject> list = projectMapper.selectList(new LambdaQueryWrapper<JobProject>()
                .eq(JobProject::getFlag, 1)
                .orderByDesc(JobProject::getId));
        enrich(list);
        return list;
    }

    public JobProject create(JobProject input) {
        if (input.getName() == null || input.getName().isBlank()) {
            throw new BusinessException("项目名称不能为空");
        }
        Long dup = projectMapper.selectCount(new LambdaQueryWrapper<JobProject>()
                .eq(JobProject::getName, input.getName().trim())
                .eq(JobProject::getFlag, 1));
        if (dup > 0) {
            throw new BusinessException("项目名称已存在: " + input.getName());
        }
        JobProject entity = new JobProject();
        entity.setName(input.getName().trim());
        entity.setDescription(input.getDescription());
        entity.setUserId(SecurityUtils.currentUserId());
        entity.setFlag(input.getFlag() != null ? input.getFlag() : 1);
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        projectMapper.insert(entity);
        enrich(List.of(entity));
        return entity;
    }

    public JobProject update(Integer id, JobProject input) {
        JobProject existing = projectMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "项目不存在");
        }
        if (input.getName() != null && !input.getName().isBlank()) {
            existing.setName(input.getName().trim());
        }
        existing.setDescription(input.getDescription());
        if (input.getFlag() != null) {
            existing.setFlag(input.getFlag());
        }
        existing.setUpdateTime(LocalDateTime.now());
        projectMapper.updateById(existing);
        enrich(List.of(existing));
        return existing;
    }

    public void delete(Integer id) {
        JobProject existing = projectMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "项目不存在");
        }
        Long jobs = jobInfoMapper.selectCount(new LambdaQueryWrapper<JobInfo>().eq(JobInfo::getProjectId, id));
        if (jobs > 0) {
            throw new BusinessException("该项目下仍有关联任务 (" + jobs + " 个)，请先迁移或删除任务后再删除项目");
        }
        existing.setFlag(0);
        existing.setUpdateTime(LocalDateTime.now());
        projectMapper.updateById(existing);
    }

    private void enrich(List<JobProject> projects) {
        if (projects == null || projects.isEmpty()) {
            return;
        }
        Map<Integer, String> userNames = userMapper.selectList(null).stream()
                .collect(Collectors.toMap(JobUser::getId, JobUser::getUsername, (a, b) -> a));
        for (JobProject p : projects) {
            p.setCreatorName(userNames.getOrDefault(p.getUserId(), "admin"));
            p.setJobCount(jobInfoMapper.selectCount(new LambdaQueryWrapper<JobInfo>().eq(JobInfo::getProjectId, p.getId())));
            p.setTemplateCount(templateMapper.selectCount(new LambdaQueryWrapper<JobTemplate>().eq(JobTemplate::getProjectId, p.getId())));
        }
    }
}

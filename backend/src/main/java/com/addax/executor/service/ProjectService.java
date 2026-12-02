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
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final JobProjectMapper projectMapper;
    private final JobInfoMapper jobInfoMapper;
    private final JobTemplateMapper templateMapper;
    private final JobUserMapper userMapper;
    private final ProjectPermissionService permissionService;

    public PageResult<JobProject> page(int page, int size, String keyword, Integer flag) {
        Set<Integer> allowed = permissionService.allowedProjectIds();
        if (allowed != null && allowed.isEmpty()) {
            return new PageResult<>(Collections.emptyList(), 0, page, size);
        }
        LambdaQueryWrapper<JobProject> qw = new LambdaQueryWrapper<>();
        if (allowed != null) {
            qw.in(JobProject::getId, allowed);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(JobProject::getName, keyword.trim())
                    .or().like(JobProject::getDescription, keyword.trim()));
        }
        if (flag != null) {
            qw.eq(JobProject::getFlag, flag);
        }
        qw.orderByDesc(JobProject::getId);
        Page<JobProject> result = projectMapper.selectPage(new Page<>(page, size), qw);
        enrich(result.getRecords());
        return PageResult.of(result);
    }

    public List<JobProject> listAllActive() {
        Set<Integer> allowed = permissionService.allowedProjectIds();
        if (allowed != null && allowed.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<JobProject> qw = new LambdaQueryWrapper<JobProject>()
                .eq(JobProject::getFlag, 1)
                .orderByDesc(JobProject::getId);
        if (allowed != null) {
            qw.in(JobProject::getId, allowed);
        }
        List<JobProject> list = projectMapper.selectList(qw);
        enrich(list);
        return list;
    }

    public JobProject create(JobProject input) {
        if (input.getName() == null || input.getName().isBlank()) {
            throw new BusinessException("项目名称不能为空");
        }
        Long dup = projectMapper.selectCount(new LambdaQueryWrapper<JobProject>()
                .eq(JobProject::getName, input.getName().trim()));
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

        // If a non-admin creates a project, auto-grant access to the creator
        if (!permissionService.isCurrentAdmin()) {
            JobUser creator = userMapper.selectById(SecurityUtils.currentUserId());
            if (creator != null) {
                Set<Integer> perms = new java.util.LinkedHashSet<>(ProjectPermissionService.parsePermissionIds(creator.getPermission()));
                perms.add(entity.getId());
                creator.setPermission(perms.stream().map(String::valueOf).collect(Collectors.joining(",")));
                userMapper.updateById(creator);
            }
        }
        enrich(List.of(entity));
        return entity;
    }

    public JobProject update(Integer id, JobProject input) {
        permissionService.assertCanAccessProject(id);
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
        permissionService.assertCanAccessProject(id);
        JobProject existing = projectMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "项目不存在");
        }
        Long jobs = jobInfoMapper.selectCount(new LambdaQueryWrapper<JobInfo>().eq(JobInfo::getProjectId, id));
        if (jobs > 0) {
            throw new BusinessException("该项目下仍有关联任务 (" + jobs + " 个)，请先迁移或删除任务后再删除项目");
        }
        projectMapper.deleteById(id);
    }

    private void enrich(List<JobProject> projects) {
        if (projects == null || projects.isEmpty()) {
            return;
        }
        List<JobUser> allUsers = userMapper.selectList(null);
        Map<Integer, String> userNames = allUsers.stream()
                .collect(Collectors.toMap(JobUser::getId, JobUser::getUsername, (a, b) -> a));
        for (JobProject p : projects) {
            p.setCreatorName(userNames.getOrDefault(p.getUserId(), "admin"));
            p.setJobCount(jobInfoMapper.selectCount(new LambdaQueryWrapper<JobInfo>().eq(JobInfo::getProjectId, p.getId())));
            p.setTemplateCount(templateMapper.selectCount(new LambdaQueryWrapper<JobTemplate>().eq(JobTemplate::getProjectId, p.getId())));
            long members = allUsers.stream().filter(u -> {
                if ("ROLE_ADMIN".equalsIgnoreCase(AuthService.normalizeRole(u.getRole()))) {
                    return true;
                }
                return ProjectPermissionService.parsePermissionIds(u.getPermission()).contains(p.getId());
            }).count();
            p.setMemberCount(members);
        }
    }
}

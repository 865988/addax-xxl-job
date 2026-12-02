package com.addax.executor.service;

import com.addax.executor.common.BusinessException;
import com.addax.executor.entity.JobUser;
import com.addax.executor.mapper.JobUserMapper;
import com.addax.executor.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Resolves real-time project-level access scope for the current user from job_user.permission.
 * ROLE_ADMIN sees all projects; ROLE_USER sees only assigned project IDs (1 or more).
 */
@Service
@RequiredArgsConstructor
public class ProjectPermissionService {

    private final JobUserMapper userMapper;

    public boolean isCurrentAdmin() {
        Integer uid = SecurityUtils.currentUserId();
        JobUser user = userMapper.selectById(uid);
        if (user == null) {
            return SecurityUtils.isAdmin();
        }
        return "ROLE_ADMIN".equalsIgnoreCase(AuthService.normalizeRole(user.getRole()));
    }

    /**
     * Returns null when the current user is an admin (unrestricted access to all projects).
     * Returns the assigned set of project IDs for regular users (may be empty).
     */
    public Set<Integer> allowedProjectIds() {
        Integer uid = SecurityUtils.currentUserId();
        JobUser user = userMapper.selectById(uid);
        if (user == null) {
            return SecurityUtils.isAdmin() ? null : Collections.emptySet();
        }
        if ("ROLE_ADMIN".equalsIgnoreCase(AuthService.normalizeRole(user.getRole()))) {
            return null;
        }
        return parsePermissionIds(user.getPermission());
    }

    public void assertCanAccessProject(Integer projectId) {
        if (projectId == null) {
            throw new BusinessException("必须指定任务所属项目");
        }
        Set<Integer> allowed = allowedProjectIds();
        if (allowed != null && !allowed.contains(projectId)) {
            throw new BusinessException(403, "您没有该项目 (ID=" + projectId + ") 的操作权限");
        }
    }

    public static Set<Integer> parsePermissionIds(String permission) {
        if (permission == null || permission.isBlank()) {
            return Collections.emptySet();
        }
        return Arrays.stream(permission.split("[,;\\s]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try {
                        return Integer.parseInt(s);
                    } catch (NumberFormatException e) {
                        return null;
                    }
                })
                .filter(id -> id != null && id > 0)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}

package com.addax.executor.service;

import com.addax.executor.common.BusinessException;
import com.addax.executor.common.PageResult;
import com.addax.executor.entity.JobUser;
import com.addax.executor.mapper.JobUserMapper;
import com.addax.executor.security.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserService {

    private final JobUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public PageResult<JobUser> page(int page, int size, String keyword) {
        LambdaQueryWrapper<JobUser> qw = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            qw.like(JobUser::getUsername, keyword.trim());
        }
        qw.orderByAsc(JobUser::getId);
        Page<JobUser> result = userMapper.selectPage(new Page<>(page, size), qw);
        result.getRecords().forEach(u -> {
            u.setRole(AuthService.normalizeRole(u.getRole()));
            u.setPassword(null);
        });
        return PageResult.of(result);
    }

    public JobUser create(JobUser input) {
        if (input.getUsername() == null || input.getUsername().isBlank()) {
            throw new BusinessException("用户名不能为空");
        }
        if (input.getPassword() == null || input.getPassword().length() < 6) {
            throw new BusinessException("初始密码不能少于 6 位");
        }
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<JobUser>()
                .eq(JobUser::getUsername, input.getUsername().trim()));
        if (exists > 0) {
            throw new BusinessException("用户名已存在: " + input.getUsername());
        }
        String role = AuthService.normalizeRole(input.getRole());
        String normalizedPerm = validateAndNormalizePermission(role, input.getPermission());
        JobUser entity = new JobUser();
        entity.setUsername(input.getUsername().trim());
        entity.setPassword(passwordEncoder.encode(input.getPassword()));
        entity.setRole(role);
        entity.setPermission(normalizedPerm);
        userMapper.insert(entity);
        entity.setPassword(null);
        return entity;
    }

    public JobUser update(Integer id, JobUser input) {
        JobUser existing = userMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "用户不存在");
        }
        if (input.getUsername() != null && !input.getUsername().isBlank()
                && !existing.getUsername().equals(input.getUsername().trim())) {
            Long dup = userMapper.selectCount(new LambdaQueryWrapper<JobUser>()
                    .eq(JobUser::getUsername, input.getUsername().trim())
                    .ne(JobUser::getId, id));
            if (dup > 0) {
                throw new BusinessException("用户名已存在: " + input.getUsername());
            }
            existing.setUsername(input.getUsername().trim());
        }
        String role = (input.getRole() != null && !input.getRole().isBlank())
                ? AuthService.normalizeRole(input.getRole())
                : AuthService.normalizeRole(existing.getRole());
        existing.setRole(role);
        existing.setPermission(validateAndNormalizePermission(role, input.getPermission()));
        if (input.getPassword() != null && !input.getPassword().isBlank()) {
            if (input.getPassword().length() < 6) {
                throw new BusinessException("密码长度不能少于 6 位");
            }
            existing.setPassword(passwordEncoder.encode(input.getPassword()));
        }
        userMapper.updateById(existing);
        existing.setPassword(null);
        return existing;
    }

    private String validateAndNormalizePermission(String role, String permission) {
        if ("ROLE_ADMIN".equalsIgnoreCase(role)) {
            return null;
        }
        var ids = ProjectPermissionService.parsePermissionIds(permission);
        if (ids.isEmpty()) {
            throw new BusinessException("普通用户必须至少分配 1 个所属项目权限");
        }
        return ids.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
    }

    public void resetPassword(Integer id, String newPassword) {
        if (newPassword == null || newPassword.length() < 6) {
            throw new BusinessException("新密码不能少于 6 位");
        }
        JobUser existing = userMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "用户不存在");
        }
        existing.setPassword(passwordEncoder.encode(newPassword));
        userMapper.updateById(existing);
    }

    public void delete(Integer id) {
        if (id.equals(SecurityUtils.currentUserId())) {
            throw new BusinessException("不能删除当前登录用户");
        }
        JobUser existing = userMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "用户不存在");
        }
        if ("ROLE_ADMIN".equals(AuthService.normalizeRole(existing.getRole()))) {
            Long adminCount = userMapper.selectCount(new LambdaQueryWrapper<JobUser>()
                    .eq(JobUser::getRole, "ROLE_ADMIN"));
            if (adminCount <= 1) {
                throw new BusinessException("不能删除系统最后一个管理员账号");
            }
        }
        userMapper.deleteById(id);
    }
}

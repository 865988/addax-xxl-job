package com.addax.executor.service;

import com.addax.executor.common.BusinessException;
import com.addax.executor.dto.ChangePasswordRequest;
import com.addax.executor.dto.LoginRequest;
import com.addax.executor.dto.LoginResponse;
import com.addax.executor.entity.JobUser;
import com.addax.executor.mapper.JobUserMapper;
import com.addax.executor.security.JwtTokenProvider;
import com.addax.executor.security.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final JobUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public LoginResponse login(LoginRequest request) {
        JobUser user = userMapper.selectOne(new LambdaQueryWrapper<JobUser>()
                .eq(JobUser::getUsername, request.getUsername().trim()));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        String role = normalizeRole(user.getRole());
        String token = jwtTokenProvider.createToken(user.getId(), user.getUsername(), role);
        return LoginResponse.builder()
                .token(token)
                .id(user.getId())
                .username(user.getUsername())
                .role(role)
                .permission(user.getPermission())
                .build();
    }

    public JobUser currentProfile() {
        Integer uid = SecurityUtils.currentUserId();
        JobUser user = userMapper.selectById(uid);
        if (user == null) {
            throw new BusinessException(401, "用户不存在");
        }
        user.setRole(normalizeRole(user.getRole()));
        user.setPassword(null);
        return user;
    }

    public void changePassword(ChangePasswordRequest request) {
        Integer uid = SecurityUtils.currentUserId();
        JobUser user = userMapper.selectById(uid);
        if (user == null) {
            throw new BusinessException(401, "用户不存在");
        }
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BusinessException(400, "原密码不正确");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userMapper.updateById(user);
    }

    public static String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            return "ROLE_USER";
        }
        if ("1".equals(role.trim()) || "ADMIN".equalsIgnoreCase(role.trim()) || "ROLE_ADMIN".equalsIgnoreCase(role.trim())) {
            return "ROLE_ADMIN";
        }
        return "ROLE_USER";
    }
}

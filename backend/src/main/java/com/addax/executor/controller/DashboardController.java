package com.addax.executor.controller;

import com.addax.executor.common.ApiResponse;
import com.addax.executor.entity.JobInfo;
import com.addax.executor.entity.JobJdbcDatasource;
import com.addax.executor.entity.JobLog;
import com.addax.executor.entity.JobProject;
import com.addax.executor.mapper.JobInfoMapper;
import com.addax.executor.mapper.JobJdbcDatasourceMapper;
import com.addax.executor.mapper.JobLogMapper;
import com.addax.executor.mapper.JobProjectMapper;
import com.addax.executor.mapper.JobTemplateMapper;
import com.addax.executor.mapper.JobUserMapper;
import com.addax.executor.service.LogRetentionService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final JobProjectMapper projectMapper;
    private final JobJdbcDatasourceMapper datasourceMapper;
    private final JobTemplateMapper templateMapper;
    private final JobInfoMapper jobInfoMapper;
    private final JobLogMapper jobLogMapper;
    private final JobUserMapper userMapper;
    private final LogRetentionService logRetentionService;

    @Value("${xxl.job.enabled:false}")
    private boolean xxlJobEnabled;

    @Value("${xxl.job.admin.addresses:}")
    private String xxlJobAdminAddresses;

    @Value("${xxl.job.executor.appname:addax-executor}")
    private String xxlJobAppName;

    @Value("${xxl.job.executor.port:9999}")
    private int xxlJobPort;

    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview() {
        long projectCount = projectMapper.selectCount(new LambdaQueryWrapper<JobProject>().eq(JobProject::getFlag, 1));
        long datasourceCount = datasourceMapper.selectCount(new LambdaQueryWrapper<JobJdbcDatasource>().ne(JobJdbcDatasource::getStatus, 0));
        long templateCount = templateMapper.selectCount(null);
        long jobCount = jobInfoMapper.selectCount(null);
        long userCount = userMapper.selectCount(null);

        long successJobs = jobInfoMapper.selectCount(new LambdaQueryWrapper<JobInfo>().eq(JobInfo::getLastHandleCode, 200));
        long failedJobs = jobInfoMapper.selectCount(new LambdaQueryWrapper<JobInfo>().eq(JobInfo::getLastHandleCode, 500));

        Map<String, Long> datasourceBreakdown = new LinkedHashMap<>();
        datasourceBreakdown.put("mysql", datasourceMapper.selectCount(
                new LambdaQueryWrapper<JobJdbcDatasource>().ne(JobJdbcDatasource::getStatus, 0).eq(JobJdbcDatasource::getDatasource, "mysql")));
        datasourceBreakdown.put("postgresql", datasourceMapper.selectCount(
                new LambdaQueryWrapper<JobJdbcDatasource>().ne(JobJdbcDatasource::getStatus, 0).eq(JobJdbcDatasource::getDatasource, "postgresql")));
        datasourceBreakdown.put("oracle", datasourceMapper.selectCount(
                new LambdaQueryWrapper<JobJdbcDatasource>().ne(JobJdbcDatasource::getStatus, 0).eq(JobJdbcDatasource::getDatasource, "oracle")));

        List<JobLog> recentLogs = jobLogMapper.selectPage(
                new Page<>(1, 8),
                new LambdaQueryWrapper<JobLog>().orderByDesc(JobLog::getId)
        ).getRecords();
        // Trim large handleMsg for dashboard list lightness
        recentLogs.forEach(l -> {
            if (l.getHandleMsg() != null && l.getHandleMsg().length() > 240) {
                l.setHandleMsg(l.getHandleMsg().substring(0, 240) + "...");
            }
        });

        Map<String, Object> xxlStatus = new LinkedHashMap<>();
        xxlStatus.put("enabled", xxlJobEnabled);
        xxlStatus.put("adminAddresses", xxlJobAdminAddresses);
        xxlStatus.put("appname", xxlJobAppName);
        xxlStatus.put("port", xxlJobPort);
        xxlStatus.put("handler", "addaxJobHandler");

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("projectCount", projectCount);
        data.put("datasourceCount", datasourceCount);
        data.put("templateCount", templateCount);
        data.put("jobCount", jobCount);
        data.put("userCount", userCount);
        data.put("successJobs", successJobs);
        data.put("failedJobs", failedJobs);
        data.put("datasourceBreakdown", datasourceBreakdown);
        data.put("recentLogs", recentLogs);
        data.put("xxlJob", xxlStatus);
        data.put("logRetention", logRetentionService.getPolicyInfo());
        return ApiResponse.ok(data);
    }
}

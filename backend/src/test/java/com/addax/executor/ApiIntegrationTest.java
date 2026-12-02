package com.addax.executor;

import com.addax.executor.entity.JobLog;
import com.addax.executor.mapper.JobLogMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class ApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JobLogMapper jobLogMapper;

    @Test
    void fullWorkflowEndToEndTest() throws Exception {
        // 1. Login as seeded admin (admin / 123456)
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andReturn();
        String adminToken = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .path("data").path("token").asString();

        // 2. Create project
        MvcResult projRes = mockMvc.perform(post("/api/projects")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"集成测试项目\",\"description\":\"Oracle与PG同步\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").isNumber())
                .andReturn();
        int projectId = objectMapper.readTree(projRes.getResponse().getContentAsString())
                .path("data").path("id").asInt();

        // 3. Create Oracle & PostgreSQL datasources (verify password masking)
        MvcResult oracleRes = mockMvc.perform(post("/api/datasources")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "datasourceName": "测试Oracle库",
                                  "datasource": "oracle",
                                  "jdbcUrl": "jdbc:oracle:thin:@127.0.0.1:1521/ORCL",
                                  "jdbcUsername": "erp_user",
                                  "jdbcPassword": "secret_password"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.jdbcPassword").value("******"))
                .andReturn();
        long oracleId = objectMapper.readTree(oracleRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        MvcResult pgRes = mockMvc.perform(post("/api/datasources")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "datasourceName": "测试PG库",
                                  "datasource": "postgresql",
                                  "jdbcUrl": "jdbc:postgresql://127.0.0.1:5432/dw",
                                  "jdbcUsername": "dw_user",
                                  "jdbcPassword": "pg_secret_password"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long pgId = objectMapper.readTree(pgRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 4. Test real JDBC connectivity against local H2 database
        mockMvc.perform(post("/api/datasources/test")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "datasource": "mysql",
                                  "jdbcUrl": "jdbc:h2:mem:addax_xxl_job;MODE=MySQL",
                                  "jdbcDriverClass": "org.h2.Driver",
                                  "jdbcUsername": "sa",
                                  "jdbcPassword": ""
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.success").value(true))
                .andExpect(jsonPath("$.data.databaseProductName").value("H2"));

        // 5. Single Build: Oracle -> PostgreSQL
        MvcResult singleBuildRes = mockMvc.perform(post("/api/build/single")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "projectId": %d,
                                  "templateId": 1,
                                  "readerDatasourceId": %d,
                                  "readerSchema": "ERP",
                                  "readerTable": "T_ORDERS",
                                  "readerColumns": ["ID", "ORDER_NO"],
                                  "writerDatasourceId": %d,
                                  "writerSchema": "ods",
                                  "writerTable": "ods_orders",
                                  "writerColumns": ["id", "order_no"],
                                  "writeMode": "update(id)",
                                  "jobDesc": "Oracle到PG订单同步"
                                }
                                """, projectId, oracleId, pgId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readerPlugin").value("oraclereader"))
                .andExpect(jsonPath("$.data.writerPlugin").value("postgresqlwriter"))
                .andReturn();
        int jobId = objectMapper.readTree(singleBuildRes.getResponse().getContentAsString())
                .path("data").path("id").asInt();

        // 6. Batch Build: PostgreSQL -> Oracle with writeMode=update
        mockMvc.perform(post("/api/build/batch")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                                {
                                  "projectId": %d,
                                  "templateId": 1,
                                  "readerDatasourceId": %d,
                                  "readerSchema": "public",
                                  "writerDatasourceId": %d,
                                  "writerSchema": "BI",
                                  "writeMode": "update",
                                  "preSqlTemplate": "delete from @table",
                                  "autoFetchColumns": false,
                                  "tableMappings": [
                                    {"readerTable": "dim_user", "writerTable": "DIM_USER"},
                                    {"readerTable": "dim_shop", "writerTable": "DIM_SHOP"}
                                  ]
                                }
                                """, projectId, pgId, oracleId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.successCount").value(2));

        // 7. Manual Run verification & XXL-JOB guide
        mockMvc.perform(post("/api/jobs/" + jobId + "/run")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.handleCode").value(200))
                .andExpect(jsonPath("$.data.executorAddress").value("MANUAL:admin"));

        mockMvc.perform(get("/api/jobs/" + jobId + "/xxl-job-guide")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.executorHandler").value("addaxJobHandler"));

        // 8. Verify 40-day log retention policy & cleanup of expired (>40 days) log
        JobLog oldLog = new JobLog();
        oldLog.setJobGroup(1);
        oldLog.setJobId(jobId);
        oldLog.setJobDesc("Expired Log");
        oldLog.setExecutorAddress("XXL-JOB");
        oldLog.setTriggerTime(LocalDateTime.now().minusDays(45));
        oldLog.setTriggerCode(200);
        oldLog.setHandleCode(200);
        oldLog.setAlarmStatus(0);
        jobLogMapper.insert(oldLog);

        mockMvc.perform(get("/api/logs/retention")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.retentionDays").value(40))
                .andExpect(jsonPath("$.data.expiredDbLogs").value(1));

        mockMvc.perform(post("/api/logs/cleanup")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deletedDbLogs").value(1));

        // 9. RBAC & Multi-Project Isolation verification: create regular user bound to projectId only
        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"username\":\"dev_user\",\"password\":\"dev123456\",\"role\":\"ROLE_USER\",\"permission\":\"%d\"}", projectId)))
                .andExpect(status().isOk());

        MvcResult userLoginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dev_user\",\"password\":\"dev123456\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String userToken = objectMapper.readTree(userLoginRes.getResponse().getContentAsString())
                .path("data").path("token").asString();

        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());

        // Regular user can only see jobs belonging to their assigned projectId
        mockMvc.perform(get("/api/jobs")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(3));

        // Admin can reassign job project ownership via batch-project endpoint
        mockMvc.perform(post("/api/jobs/batch-project")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"jobIds\":[%d],\"projectId\":1}", jobId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updated").value(1));

        // After jobId moved to project 1, dev_user (bound only to projectId) now sees 2 jobs instead of 3
        mockMvc.perform(get("/api/jobs")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2));

        // 10. Dashboard overview sanity check
        MvcResult dashRes = mockMvc.perform(get("/api/dashboard/overview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode dashData = objectMapper.readTree(dashRes.getResponse().getContentAsString()).path("data");
        assertThat(dashData.path("jobCount").asLong()).isGreaterThanOrEqualTo(3L);
        assertThat(dashData.path("logRetention").path("retentionDays").asInt()).isEqualTo(40);
    }
}

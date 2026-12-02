package com.addax.executor.service;

import com.addax.executor.addax.DatabaseType;
import com.addax.executor.common.AesCryptoUtil;
import com.addax.executor.common.BusinessException;
import com.addax.executor.common.PageResult;
import com.addax.executor.dto.ColumnMetaDto;
import com.addax.executor.dto.DatasourceTestResult;
import com.addax.executor.entity.JobJdbcDatasource;
import com.addax.executor.mapper.JobJdbcDatasourceMapper;
import com.addax.executor.security.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class DatasourceService {

    private static final String MASKED_PASSWORD = "******";
    private static final int CONNECT_TIMEOUT_SECONDS = 8;

    private final JobJdbcDatasourceMapper datasourceMapper;
    private final AesCryptoUtil aesCryptoUtil;

    public PageResult<JobJdbcDatasource> page(int page, int size, String keyword, String datasourceType) {
        LambdaQueryWrapper<JobJdbcDatasource> qw = new LambdaQueryWrapper<>();
        qw.ne(JobJdbcDatasource::getStatus, 0);
        if (keyword != null && !keyword.isBlank()) {
            qw.and(w -> w.like(JobJdbcDatasource::getDatasourceName, keyword.trim())
                    .or().like(JobJdbcDatasource::getJdbcUrl, keyword.trim())
                    .or().like(JobJdbcDatasource::getDatasourceGroup, keyword.trim()));
        }
        if (datasourceType != null && !datasourceType.isBlank()) {
            qw.eq(JobJdbcDatasource::getDatasource, datasourceType.trim().toLowerCase());
        }
        qw.orderByDesc(JobJdbcDatasource::getId);
        Page<JobJdbcDatasource> result = datasourceMapper.selectPage(new Page<>(page, size), qw);
        result.getRecords().forEach(this::maskPassword);
        return PageResult.of(result);
    }

    public List<JobJdbcDatasource> listAllEnabled(String datasourceType) {
        LambdaQueryWrapper<JobJdbcDatasource> qw = new LambdaQueryWrapper<>();
        qw.eq(JobJdbcDatasource::getStatus, 1);
        if (datasourceType != null && !datasourceType.isBlank()) {
            qw.eq(JobJdbcDatasource::getDatasource, datasourceType.trim().toLowerCase());
        }
        qw.orderByDesc(JobJdbcDatasource::getId);
        List<JobJdbcDatasource> list = datasourceMapper.selectList(qw);
        list.forEach(this::maskPassword);
        return list;
    }

    public JobJdbcDatasource getByIdRaw(Long id) {
        JobJdbcDatasource ds = datasourceMapper.selectById(id);
        if (ds == null || Integer.valueOf(0).equals(ds.getStatus())) {
            throw new BusinessException(404, "数据源不存在: ID=" + id);
        }
        return ds;
    }

    public JobJdbcDatasource getByIdMasked(Long id) {
        JobJdbcDatasource ds = getByIdRaw(id);
        maskPassword(ds);
        return ds;
    }

    public JobJdbcDatasource create(JobJdbcDatasource input) {
        DatabaseType dbType = DatabaseType.fromCode(input.getDatasource());
        if (input.getDatasourceName() == null || input.getDatasourceName().isBlank()) {
            throw new BusinessException("数据源名称不能为空");
        }
        if (input.getJdbcUrl() == null || input.getJdbcUrl().isBlank()) {
            throw new BusinessException("JDBC URL 不能为空");
        }
        JobJdbcDatasource entity = new JobJdbcDatasource();
        entity.setDatasourceName(input.getDatasourceName().trim());
        entity.setDatasource(dbType.getCode());
        entity.setDatasourceGroup(input.getDatasourceGroup() != null && !input.getDatasourceGroup().isBlank()
                ? input.getDatasourceGroup().trim() : "Default");
        entity.setDatabaseName(input.getDatabaseName());
        entity.setJdbcUsername(input.getJdbcUsername());
        entity.setJdbcPassword(aesCryptoUtil.encrypt(input.getJdbcPassword()));
        entity.setJdbcUrl(input.getJdbcUrl().trim());
        entity.setJdbcDriverClass(input.getJdbcDriverClass() != null && !input.getJdbcDriverClass().isBlank()
                ? input.getJdbcDriverClass().trim() : dbType.getDefaultDriver());
        entity.setZkAdress(input.getZkAdress());
        entity.setStatus(input.getStatus() != null ? input.getStatus() : 1);
        entity.setComments(input.getComments());
        entity.setCreateBy(SecurityUtils.currentUsername());
        entity.setCreateDate(LocalDateTime.now());
        entity.setUpdateBy(SecurityUtils.currentUsername());
        entity.setUpdateDate(LocalDateTime.now());
        datasourceMapper.insert(entity);
        maskPassword(entity);
        return entity;
    }

    public JobJdbcDatasource update(Long id, JobJdbcDatasource input) {
        JobJdbcDatasource existing = getByIdRaw(id);
        DatabaseType dbType = input.getDatasource() != null && !input.getDatasource().isBlank()
                ? DatabaseType.fromCode(input.getDatasource())
                : DatabaseType.fromCode(existing.getDatasource());

        if (input.getDatasourceName() != null && !input.getDatasourceName().isBlank()) {
            existing.setDatasourceName(input.getDatasourceName().trim());
        }
        existing.setDatasource(dbType.getCode());
        if (input.getDatasourceGroup() != null) {
            existing.setDatasourceGroup(input.getDatasourceGroup().trim());
        }
        existing.setDatabaseName(input.getDatabaseName());
        existing.setJdbcUsername(input.getJdbcUsername());
        if (input.getJdbcPassword() != null && !input.getJdbcPassword().isBlank()
                && !MASKED_PASSWORD.equals(input.getJdbcPassword())) {
            existing.setJdbcPassword(aesCryptoUtil.encrypt(input.getJdbcPassword()));
        }
        if (input.getJdbcUrl() != null && !input.getJdbcUrl().isBlank()) {
            existing.setJdbcUrl(input.getJdbcUrl().trim());
        }
        existing.setJdbcDriverClass(input.getJdbcDriverClass() != null && !input.getJdbcDriverClass().isBlank()
                ? input.getJdbcDriverClass().trim() : dbType.getDefaultDriver());
        existing.setZkAdress(input.getZkAdress());
        if (input.getStatus() != null) {
            existing.setStatus(input.getStatus());
        }
        existing.setComments(input.getComments());
        existing.setUpdateBy(SecurityUtils.currentUsername());
        existing.setUpdateDate(LocalDateTime.now());
        datasourceMapper.updateById(existing);
        maskPassword(existing);
        return existing;
    }

    public void delete(Long id) {
        JobJdbcDatasource existing = getByIdRaw(id);
        existing.setStatus(0);
        existing.setUpdateBy(SecurityUtils.currentUsername());
        existing.setUpdateDate(LocalDateTime.now());
        datasourceMapper.updateById(existing);
    }

    /**
     * Tests real JDBC connectivity for either an unsaved form payload or an existing saved datasource.
     */
    public DatasourceTestResult testConnection(JobJdbcDatasource payload) {
        String jdbcUrl = payload.getJdbcUrl();
        String username = payload.getJdbcUsername();
        String plainPassword = payload.getJdbcPassword();
        String driverClass = payload.getJdbcDriverClass();
        String dsType = payload.getDatasource();

        if (payload.getId() != null) {
            JobJdbcDatasource saved = getByIdRaw(payload.getId());
            if (jdbcUrl == null || jdbcUrl.isBlank()) jdbcUrl = saved.getJdbcUrl();
            if (username == null) username = saved.getJdbcUsername();
            if (plainPassword == null || plainPassword.isBlank() || MASKED_PASSWORD.equals(plainPassword)) {
                plainPassword = aesCryptoUtil.decrypt(saved.getJdbcPassword());
            }
            if (driverClass == null || driverClass.isBlank()) driverClass = saved.getJdbcDriverClass();
            if (dsType == null || dsType.isBlank()) dsType = saved.getDatasource();
        }

        if (jdbcUrl == null || jdbcUrl.isBlank()) {
            return DatasourceTestResult.builder().success(false).message("JDBC URL 不能为空").build();
        }
        if ((driverClass == null || driverClass.isBlank()) && dsType != null && !dsType.isBlank()) {
            driverClass = DatabaseType.fromCode(dsType).getDefaultDriver();
        }

        long start = System.currentTimeMillis();
        try (Connection conn = openJdbcConnection(jdbcUrl, driverClass, username, plainPassword)) {
            boolean valid = conn.isValid(CONNECT_TIMEOUT_SECONDS);
            DatabaseMetaData meta = conn.getMetaData();
            long latency = System.currentTimeMillis() - start;
            if (!valid) {
                return DatasourceTestResult.builder()
                        .success(false)
                        .latencyMs(latency)
                        .message("连接已建立但有效性校验未通过")
                        .build();
            }
            return DatasourceTestResult.builder()
                    .success(true)
                    .latencyMs(latency)
                    .databaseProductName(meta.getDatabaseProductName())
                    .databaseProductVersion(meta.getDatabaseProductVersion())
                    .message("数据库连接测试成功 (" + latency + " ms)")
                    .build();
        } catch (Exception e) {
            long latency = System.currentTimeMillis() - start;
            log.warn("JDBC connectivity test failed for url={}: {}", jdbcUrl, e.getMessage());
            return DatasourceTestResult.builder()
                    .success(false)
                    .latencyMs(latency)
                    .message("连接失败: " + e.getMessage())
                    .build();
        }
    }

    public List<String> listSchemas(Long datasourceId) {
        JobJdbcDatasource ds = getByIdRaw(datasourceId);
        DatabaseType type = DatabaseType.fromCode(ds.getDatasource());
        String plainPwd = aesCryptoUtil.decrypt(ds.getJdbcPassword());

        try (Connection conn = openJdbcConnection(ds.getJdbcUrl(), ds.getJdbcDriverClass(), ds.getJdbcUsername(), plainPwd)) {
            DatabaseMetaData meta = conn.getMetaData();
            List<String> schemas = new ArrayList<>();
            if (type == DatabaseType.MYSQL) {
                try (ResultSet rs = meta.getCatalogs()) {
                    while (rs.next()) {
                        String cat = rs.getString(1);
                        if (!isSystemSchema(type, cat)) {
                            schemas.add(cat);
                        }
                    }
                }
                if (schemas.isEmpty() && conn.getCatalog() != null) {
                    schemas.add(conn.getCatalog());
                }
            } else {
                try (ResultSet rs = meta.getSchemas()) {
                    while (rs.next()) {
                        String sch = rs.getString("TABLE_SCHEM");
                        if (!isSystemSchema(type, sch)) {
                            schemas.add(sch);
                        }
                    }
                }
            }
            return schemas;
        } catch (Exception e) {
            throw new BusinessException("探查 Schema 列表失败: " + e.getMessage(), e);
        }
    }

    public List<String> listTables(Long datasourceId, String schema) {
        JobJdbcDatasource ds = getByIdRaw(datasourceId);
        DatabaseType type = DatabaseType.fromCode(ds.getDatasource());
        String plainPwd = aesCryptoUtil.decrypt(ds.getJdbcPassword());

        try (Connection conn = openJdbcConnection(ds.getJdbcUrl(), ds.getJdbcDriverClass(), ds.getJdbcUsername(), plainPwd)) {
            DatabaseMetaData meta = conn.getMetaData();
            String catalog = null;
            String schemaPattern = null;
            if (type == DatabaseType.MYSQL) {
                catalog = (schema != null && !schema.isBlank()) ? schema.trim() : conn.getCatalog();
            } else if (type == DatabaseType.ORACLE) {
                schemaPattern = (schema != null && !schema.isBlank())
                        ? schema.trim().toUpperCase()
                        : (ds.getJdbcUsername() != null ? ds.getJdbcUsername().trim().toUpperCase() : null);
            } else {
                schemaPattern = (schema != null && !schema.isBlank()) ? schema.trim() : "public";
            }

            List<String> tables = new ArrayList<>();
            try (ResultSet rs = meta.getTables(catalog, schemaPattern, "%", new String[]{"TABLE", "VIEW"})) {
                while (rs.next()) {
                    tables.add(rs.getString("TABLE_NAME"));
                }
            }
            return tables;
        } catch (Exception e) {
            throw new BusinessException("探查表列表失败: " + e.getMessage(), e);
        }
    }

    public List<ColumnMetaDto> listColumns(Long datasourceId, String schema, String tableName) {
        if (tableName == null || tableName.isBlank()) {
            throw new BusinessException("表名不能为空");
        }
        JobJdbcDatasource ds = getByIdRaw(datasourceId);
        DatabaseType type = DatabaseType.fromCode(ds.getDatasource());
        String plainPwd = aesCryptoUtil.decrypt(ds.getJdbcPassword());

        try (Connection conn = openJdbcConnection(ds.getJdbcUrl(), ds.getJdbcDriverClass(), ds.getJdbcUsername(), plainPwd)) {
            DatabaseMetaData meta = conn.getMetaData();
            String catalog = null;
            String schemaPattern = null;
            String tablePattern = tableName.trim();
            if (tablePattern.contains(".")) {
                String[] parts = tablePattern.split("\\.", 2);
                schema = parts[0];
                tablePattern = parts[1];
            }

            if (type == DatabaseType.MYSQL) {
                catalog = (schema != null && !schema.isBlank()) ? schema.trim() : conn.getCatalog();
            } else if (type == DatabaseType.ORACLE) {
                schemaPattern = (schema != null && !schema.isBlank())
                        ? schema.trim().toUpperCase()
                        : (ds.getJdbcUsername() != null ? ds.getJdbcUsername().trim().toUpperCase() : null);
                tablePattern = tablePattern.toUpperCase();
            } else {
                schemaPattern = (schema != null && !schema.isBlank()) ? schema.trim() : "public";
            }

            Set<String> pkCols = new HashSet<>();
            try (ResultSet pkRs = meta.getPrimaryKeys(catalog, schemaPattern, tablePattern)) {
                while (pkRs.next()) {
                    pkCols.add(pkRs.getString("COLUMN_NAME"));
                }
            }

            List<ColumnMetaDto> columns = new ArrayList<>();
            try (ResultSet colRs = meta.getColumns(catalog, schemaPattern, tablePattern, "%")) {
                while (colRs.next()) {
                    String colName = colRs.getString("COLUMN_NAME");
                    columns.add(ColumnMetaDto.builder()
                            .name(colName)
                            .typeName(colRs.getString("TYPE_NAME"))
                            .columnSize(colRs.getInt("COLUMN_SIZE"))
                            .nullable(colRs.getInt("NULLABLE") != DatabaseMetaData.columnNoNulls)
                            .primaryKey(pkCols.contains(colName))
                            .remarks(colRs.getString("REMARKS"))
                            .build());
                }
            }
            return columns;
        } catch (Exception e) {
            throw new BusinessException("探查表字段失败: " + e.getMessage(), e);
        }
    }

    /**
     * Parses output columns for a custom querySql.
     * Prefers live JDBC PreparedStatement metadata, with a safe SQL SELECT-clause fallback when offline.
     */
    public List<ColumnMetaDto> parseSqlColumns(Long datasourceId, String querySql) {
        if (querySql == null || querySql.isBlank()) {
            throw new BusinessException("SQL 语句不能为空");
        }
        JobJdbcDatasource ds = getByIdRaw(datasourceId);
        String plainPwd = aesCryptoUtil.decrypt(ds.getJdbcPassword());
        try (Connection conn = openJdbcConnection(ds.getJdbcUrl(), ds.getJdbcDriverClass(), ds.getJdbcUsername(), plainPwd);
             var ps = conn.prepareStatement(querySql.trim())) {
            ps.setMaxRows(1);
            var rsMeta = ps.getMetaData();
            if (rsMeta != null && rsMeta.getColumnCount() > 0) {
                List<ColumnMetaDto> result = new ArrayList<>();
                for (int i = 1; i <= rsMeta.getColumnCount(); i++) {
                    String label = rsMeta.getColumnLabel(i);
                    String name = (label != null && !label.isBlank()) ? label : rsMeta.getColumnName(i);
                    result.add(ColumnMetaDto.builder()
                            .name(name)
                            .typeName(rsMeta.getColumnTypeName(i))
                            .columnSize(rsMeta.getColumnDisplaySize(i))
                            .nullable(rsMeta.isNullable(i) != java.sql.ResultSetMetaData.columnNoNulls)
                            .primaryKey(false)
                            .build());
                }
                return result;
            }
        } catch (Exception e) {
            log.debug("JDBC metadata parse failed for querySql, falling back to static SQL parser: {}", e.getMessage());
        }
        return parseSelectColumnsFallback(querySql);
    }

    private List<ColumnMetaDto> parseSelectColumnsFallback(String sql) {
        String cleaned = sql.replaceAll("\\s+", " ").trim();
        var matcher = java.util.regex.Pattern.compile("(?i)^select\\s+(?:distinct\\s+)?(.+?)\\s+from\\s+").matcher(cleaned);
        if (!matcher.find()) {
            throw new BusinessException("无法解析 SQL 字段，请检查 SELECT ... FROM 语法或确认数据源连通性");
        }
        String selectClause = matcher.group(1);
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        for (char ch : selectClause.toCharArray()) {
            if (ch == '(') depth++;
            else if (ch == ')') depth = Math.max(0, depth - 1);
            if (ch == ',' && depth == 0) {
                parts.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        if (!current.isEmpty()) {
            parts.add(current.toString().trim());
        }
        List<ColumnMetaDto> cols = new ArrayList<>();
        for (String expr : parts) {
            if (expr.isBlank() || "*".equals(expr) || expr.endsWith(".*")) {
                continue;
            }
            String colName = expr;
            var asMatcher = java.util.regex.Pattern.compile("(?i)\\s+as\\s+([`\"\\[]?[\\w$]+[`\"\\]]?)$").matcher(expr);
            if (asMatcher.find()) {
                colName = asMatcher.group(1);
            } else {
                String[] tokens = expr.split("\\s+");
                colName = tokens[tokens.length - 1];
            }
            if (colName.contains(".")) {
                colName = colName.substring(colName.lastIndexOf('.') + 1);
            }
            colName = colName.replaceAll("[`\"\\[\\]]", "").trim();
            if (!colName.isBlank()) {
                cols.add(ColumnMetaDto.builder().name(colName).typeName("SQL_COL").nullable(true).primaryKey(false).build());
            }
        }
        return cols;
    }

    private Connection openJdbcConnection(String jdbcUrl, String driverClass, String username, String password) throws Exception {
        if (driverClass != null && !driverClass.isBlank()) {
            Class.forName(driverClass);
        }
        DriverManager.setLoginTimeout(CONNECT_TIMEOUT_SECONDS);
        Properties props = new Properties();
        if (username != null) {
            props.setProperty("user", username);
        }
        if (password != null) {
            props.setProperty("password", password);
        }
        if (jdbcUrl.startsWith("jdbc:oracle:")) {
            props.setProperty("oracle.net.CONNECT_TIMEOUT", String.valueOf(CONNECT_TIMEOUT_SECONDS * 1000));
        } else if (jdbcUrl.startsWith("jdbc:postgresql:")) {
            props.setProperty("connectTimeout", String.valueOf(CONNECT_TIMEOUT_SECONDS));
        } else if (jdbcUrl.startsWith("jdbc:mysql:")) {
            props.setProperty("connectTimeout", String.valueOf(CONNECT_TIMEOUT_SECONDS * 1000));
        }
        return DriverManager.getConnection(jdbcUrl, props);
    }

    private boolean isSystemSchema(DatabaseType type, String name) {
        if (name == null) return true;
        String lower = name.toLowerCase();
        return switch (type) {
            case MYSQL -> Set.of("information_schema", "mysql", "performance_schema", "sys").contains(lower);
            case POSTGRESQL -> lower.startsWith("pg_") || "information_schema".equals(lower);
            case ORACLE -> Set.of("sys", "system", "outln", "xdb", "ctxsys", "mdsys", "orddata",
                    "ordsys", "wmsys", "dbsnmp", "appqossys", "gsmadmin_internal", "au_sys").contains(lower);
        };
    }

    private void maskPassword(JobJdbcDatasource ds) {
        if (ds != null) {
            boolean hasPwd = ds.getJdbcPassword() != null && !ds.getJdbcPassword().isBlank();
            ds.setPasswordConfigured(hasPwd);
            ds.setJdbcPassword(hasPwd ? MASKED_PASSWORD : "");
        }
    }
}

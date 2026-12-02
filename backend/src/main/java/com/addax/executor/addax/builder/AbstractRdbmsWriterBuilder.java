package com.addax.executor.addax.builder;

import com.addax.executor.common.BusinessException;
import com.addax.executor.dto.SingleBuildRequest;
import com.addax.executor.entity.JobJdbcDatasource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public abstract class AbstractRdbmsWriterBuilder implements AddaxWriterBuilder {

    @Override
    public Map<String, Object> build(JobJdbcDatasource datasource, String plainPassword, SingleBuildRequest request) {
        if (request.getWriterTable() == null || request.getWriterTable().isBlank()) {
            throw new BusinessException("必须指定 Writer 目标表名");
        }

        String writeMode = (request.getWriteMode() == null || request.getWriteMode().isBlank())
                ? "insert"
                : request.getWriteMode().trim();
        if (!supportType().isValidWriteMode(writeMode)) {
            throw new BusinessException(String.format(
                    "%s Writer 不支持 writeMode [%s]，允许模式: %s 或 update(pk1,pk2)",
                    supportType().getDisplayName(), writeMode, supportType().getSupportedWriteModes()
            ));
        }

        Map<String, Object> parameter = new LinkedHashMap<>();
        parameter.put("username", datasource.getJdbcUsername() == null ? "" : datasource.getJdbcUsername());
        parameter.put("password", plainPassword == null ? "" : plainPassword);
        parameter.put("writeMode", writeMode);

        List<String> columns = (request.getWriterColumns() == null || request.getWriterColumns().isEmpty())
                ? List.of("*")
                : request.getWriterColumns().stream()
                .filter(c -> c != null && !c.isBlank())
                .map(String::trim)
                .toList();
        parameter.put("column", columns.isEmpty() ? List.of("*") : columns);

        if (request.getWriterPreSql() != null && !request.getWriterPreSql().isEmpty()) {
            List<String> preSql = request.getWriterPreSql().stream()
                    .filter(s -> s != null && !s.isBlank())
                    .map(String::trim)
                    .toList();
            if (!preSql.isEmpty()) {
                parameter.put("preSql", preSql);
            }
        }
        if (request.getWriterPostSql() != null && !request.getWriterPostSql().isEmpty()) {
            List<String> postSql = request.getWriterPostSql().stream()
                    .filter(s -> s != null && !s.isBlank())
                    .map(String::trim)
                    .toList();
            if (!postSql.isEmpty()) {
                parameter.put("postSql", postSql);
            }
        }

        parameter.put("batchSize", request.getBatchSize() != null && request.getBatchSize() > 0 ? request.getBatchSize() : 1024);

        Map<String, Object> connection = new LinkedHashMap<>();
        connection.put("jdbcUrl", datasource.getJdbcUrl());
        connection.put("table", List.of(qualifyTable(request.getWriterSchema(), request.getWriterTable().trim())));
        parameter.put("connection", connection);

        customizeParameter(parameter, datasource, request);

        Map<String, Object> writer = new LinkedHashMap<>();
        writer.put("name", supportType().getWriterPlugin());
        writer.put("parameter", parameter);
        return writer;
    }

    protected void customizeParameter(Map<String, Object> parameter, JobJdbcDatasource datasource, SingleBuildRequest request) {
        if (request.getWriterSession() != null && !request.getWriterSession().isEmpty()) {
            List<String> session = request.getWriterSession().stream()
                    .filter(s -> s != null && !s.isBlank())
                    .map(String::trim)
                    .toList();
            if (!session.isEmpty()) {
                parameter.put("session", session);
            }
        }
    }

    protected String qualifyTable(String schema, String table) {
        if (table.contains(".") || schema == null || schema.isBlank()) {
            return table;
        }
        return schema.trim() + "." + table;
    }
}

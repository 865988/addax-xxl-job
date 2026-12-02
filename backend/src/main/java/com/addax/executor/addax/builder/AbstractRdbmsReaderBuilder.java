package com.addax.executor.addax.builder;

import com.addax.executor.common.BusinessException;
import com.addax.executor.dto.SingleBuildRequest;
import com.addax.executor.entity.JobJdbcDatasource;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public abstract class AbstractRdbmsReaderBuilder implements AddaxReaderBuilder {

    @Override
    public Map<String, Object> build(JobJdbcDatasource datasource, String plainPassword, SingleBuildRequest request) {
        Map<String, Object> parameter = new LinkedHashMap<>();
        parameter.put("username", datasource.getJdbcUsername() == null ? "" : datasource.getJdbcUsername());
        parameter.put("password", plainPassword == null ? "" : plainPassword);

        boolean hasQuerySql = request.getQuerySql() != null && !request.getQuerySql().isBlank();
        Map<String, Object> connection = new LinkedHashMap<>();
        connection.put("jdbcUrl", datasource.getJdbcUrl());

        if (hasQuerySql) {
            connection.put("querySql", List.of(request.getQuerySql().trim()));
        } else {
            if (request.getReaderTable() == null || request.getReaderTable().isBlank()) {
                throw new BusinessException("表模式下必须指定 Reader 源表名，或填写自定义 querySql");
            }
            List<String> columns = (request.getReaderColumns() == null || request.getReaderColumns().isEmpty())
                    ? List.of("*")
                    : request.getReaderColumns().stream()
                    .filter(c -> c != null && !c.isBlank())
                    .map(String::trim)
                    .toList();
            parameter.put("column", columns.isEmpty() ? List.of("*") : columns);

            if (request.getSplitPk() != null && !request.getSplitPk().isBlank()) {
                parameter.put("splitPk", request.getSplitPk().trim());
            }
            if (Boolean.TRUE.equals(request.getAutoPk())) {
                parameter.put("autoPk", true);
            }
            if (request.getWhere() != null && !request.getWhere().isBlank()) {
                parameter.put("where", request.getWhere().trim());
            }
            String qualifiedTable = qualifyTable(request.getReaderSchema(), request.getReaderTable().trim());
            connection.put("table", List.of(qualifiedTable));
        }

        if (request.getReaderPreSql() != null && !request.getReaderPreSql().isEmpty()) {
            List<String> preSql = request.getReaderPreSql().stream()
                    .filter(s -> s != null && !s.isBlank())
                    .map(String::trim)
                    .toList();
            if (!preSql.isEmpty()) {
                parameter.put("preSql", preSql);
            }
        }

        parameter.put("fetchSize", request.getFetchSize() != null && request.getFetchSize() > 0 ? request.getFetchSize() : 2048);
        parameter.put("connection", connection);

        customizeParameter(parameter, datasource, request);

        Map<String, Object> reader = new LinkedHashMap<>();
        reader.put("name", supportType().getReaderPlugin());
        reader.put("parameter", parameter);
        return reader;
    }

    protected void customizeParameter(Map<String, Object> parameter, JobJdbcDatasource datasource, SingleBuildRequest request) {
        if (request.getReaderSession() != null && !request.getReaderSession().isEmpty()) {
            List<String> session = request.getReaderSession().stream()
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

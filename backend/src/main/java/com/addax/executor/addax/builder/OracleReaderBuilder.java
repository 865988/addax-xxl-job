package com.addax.executor.addax.builder;

import com.addax.executor.addax.DatabaseType;
import com.addax.executor.dto.SingleBuildRequest;
import com.addax.executor.entity.JobJdbcDatasource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class OracleReaderBuilder extends AbstractRdbmsReaderBuilder {

    private static final List<String> DEFAULT_ORACLE_SESSION = List.of(
            "alter session set NLS_DATE_FORMAT='yyyy-mm-dd hh24:mi:ss'",
            "alter session set NLS_TIMESTAMP_FORMAT='yyyy-mm-dd hh24:mi:ss'",
            "alter session set NLS_TIMESTAMP_TZ_FORMAT='yyyy-mm-dd hh24:mi:ss'",
            "alter session set TIME_ZONE='Asia/Shanghai'"
    );

    @Override
    public DatabaseType supportType() {
        return DatabaseType.ORACLE;
    }

    @Override
    protected void customizeParameter(Map<String, Object> parameter, JobJdbcDatasource datasource, SingleBuildRequest request) {
        if (request.getReaderSession() != null && !request.getReaderSession().isEmpty()) {
            super.customizeParameter(parameter, datasource, request);
        } else {
            parameter.put("session", DEFAULT_ORACLE_SESSION);
        }
    }
}

package com.addax.executor.addax.builder;

import com.addax.executor.addax.DatabaseType;
import com.addax.executor.dto.SingleBuildRequest;
import com.addax.executor.entity.JobJdbcDatasource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class MysqlWriterBuilder extends AbstractRdbmsWriterBuilder {

    @Override
    public DatabaseType supportType() {
        return DatabaseType.MYSQL;
    }

    @Override
    protected void customizeParameter(Map<String, Object> parameter, JobJdbcDatasource datasource, SingleBuildRequest request) {
        if (request.getWriterSession() != null && !request.getWriterSession().isEmpty()) {
            super.customizeParameter(parameter, datasource, request);
        } else {
            parameter.put("session", List.of("set session sql_mode='ANSI'"));
        }
    }
}

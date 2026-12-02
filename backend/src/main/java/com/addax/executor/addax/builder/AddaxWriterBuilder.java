package com.addax.executor.addax.builder;

import com.addax.executor.addax.DatabaseType;
import com.addax.executor.dto.SingleBuildRequest;
import com.addax.executor.entity.JobJdbcDatasource;

import java.util.Map;

public interface AddaxWriterBuilder {
    DatabaseType supportType();

    Map<String, Object> build(JobJdbcDatasource datasource, String plainPassword, SingleBuildRequest request);
}

package com.addax.executor.addax.builder;

import com.addax.executor.addax.DatabaseType;
import org.springframework.stereotype.Component;

@Component
public class PostgresqlReaderBuilder extends AbstractRdbmsReaderBuilder {
    @Override
    public DatabaseType supportType() {
        return DatabaseType.POSTGRESQL;
    }
}

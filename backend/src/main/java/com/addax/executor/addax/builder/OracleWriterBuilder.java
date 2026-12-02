package com.addax.executor.addax.builder;

import com.addax.executor.addax.DatabaseType;
import org.springframework.stereotype.Component;

/**
 * Addax OracleWriter builder.
 * Supports writeMode: insert, update, or update(col1,col2) per wgzhao/Addax OracleWriter.java.
 */
@Component
public class OracleWriterBuilder extends AbstractRdbmsWriterBuilder {
    @Override
    public DatabaseType supportType() {
        return DatabaseType.ORACLE;
    }
}

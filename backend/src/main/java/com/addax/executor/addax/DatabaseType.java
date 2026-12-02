package com.addax.executor.addax;

import com.addax.executor.common.BusinessException;
import lombok.Getter;

import java.util.List;
import java.util.Locale;

@Getter
public enum DatabaseType {
    MYSQL(
            "mysql",
            "MySQL",
            "com.mysql.cj.jdbc.Driver",
            "mysqlreader",
            "mysqlwriter",
            List.of("insert", "replace", "update")
    ),
    POSTGRESQL(
            "postgresql",
            "PostgreSQL",
            "org.postgresql.Driver",
            "postgresqlreader",
            "postgresqlwriter",
            List.of("insert", "update", "copy")
    ),
    ORACLE(
            "oracle",
            "Oracle",
            "oracle.jdbc.OracleDriver",
            "oraclereader",
            "oraclewriter",
            List.of("insert", "update")
    );

    private final String code;
    private final String displayName;
    private final String defaultDriver;
    private final String readerPlugin;
    private final String writerPlugin;
    private final List<String> supportedWriteModes;

    DatabaseType(String code, String displayName, String defaultDriver,
                 String readerPlugin, String writerPlugin, List<String> supportedWriteModes) {
        this.code = code;
        this.displayName = displayName;
        this.defaultDriver = defaultDriver;
        this.readerPlugin = readerPlugin;
        this.writerPlugin = writerPlugin;
        this.supportedWriteModes = supportedWriteModes;
    }

    public static DatabaseType fromCode(String code) {
        if (code == null || code.isBlank()) {
            throw new BusinessException("数据源类型不能为空");
        }
        String normalized = code.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "mysql", "mariadb" -> MYSQL;
            case "postgresql", "postgres", "pg" -> POSTGRESQL;
            case "oracle" -> ORACLE;
            default -> throw new BusinessException("不支持的数据源类型: " + code + "，仅支持 mysql / postgresql / oracle");
        };
    }

    public boolean isValidWriteMode(String writeMode) {
        if (writeMode == null || writeMode.isBlank()) {
            return true;
        }
        String lower = writeMode.trim().toLowerCase(Locale.ROOT);
        if (supportedWriteModes.contains(lower)) {
            return true;
        }
        // Addax supports update(pk1,pk2) syntax for Oracle, PostgreSQL, and MySQL writers
        return lower.startsWith("update(") && lower.endsWith(")");
    }
}

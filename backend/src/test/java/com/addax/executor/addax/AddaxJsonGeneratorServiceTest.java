package com.addax.executor.addax;

import com.addax.executor.addax.builder.MysqlReaderBuilder;
import com.addax.executor.addax.builder.MysqlWriterBuilder;
import com.addax.executor.addax.builder.OracleReaderBuilder;
import com.addax.executor.addax.builder.OracleWriterBuilder;
import com.addax.executor.addax.builder.PostgresqlReaderBuilder;
import com.addax.executor.addax.builder.PostgresqlWriterBuilder;
import com.addax.executor.common.AesCryptoUtil;
import com.addax.executor.common.BusinessException;
import com.addax.executor.dto.SingleBuildRequest;
import com.addax.executor.entity.JobJdbcDatasource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AddaxJsonGeneratorServiceTest {

    private AddaxJsonGeneratorService generatorService;
    private AesCryptoUtil cryptoUtil;
    private ObjectMapper objectMapper;
    private Map<DatabaseType, JobJdbcDatasource> datasources;

    @BeforeEach
    void setUp() {
        objectMapper = JsonMapper.builder().build();
        cryptoUtil = new AesCryptoUtil("UnitTestAesSecretKey2026!!");
        generatorService = new AddaxJsonGeneratorService(
                List.of(new MysqlReaderBuilder(), new PostgresqlReaderBuilder(), new OracleReaderBuilder()),
                List.of(new MysqlWriterBuilder(), new PostgresqlWriterBuilder(), new OracleWriterBuilder()),
                cryptoUtil,
                objectMapper
        );

        datasources = Map.of(
                DatabaseType.MYSQL, ds("mysql", "jdbc:mysql://10.0.0.1:3306/app", "root", "mysql_pwd"),
                DatabaseType.POSTGRESQL, ds("postgresql", "jdbc:postgresql://10.0.0.2:5432/dw", "pguser", "pg_pwd"),
                DatabaseType.ORACLE, ds("oracle", "jdbc:oracle:thin:@10.0.0.3:1521/ORCL", "scott", "tiger")
        );
    }

    @Test
    void shouldGenerateValidAddaxJsonForAllNineDatabasePairs() {
        for (DatabaseType readerType : DatabaseType.values()) {
            for (DatabaseType writerType : DatabaseType.values()) {
                SingleBuildRequest req = new SingleBuildRequest();
                req.setReaderTable("orders");
                req.setReaderColumns(List.of("id", "order_no", "amount"));
                req.setWriterTable("ods_orders");
                req.setWriterColumns(List.of("id", "order_no", "amount"));
                req.setWriteMode("insert");
                req.setWriterPreSql(List.of("truncate table @table"));
                req.setChannel(4);

                String json = generatorService.generateJobJson(
                        datasources.get(readerType),
                        datasources.get(writerType),
                        req
                );

                JsonNode root = objectMapper.readTree(json);
                JsonNode reader = root.path("job").path("content").path("reader");
                JsonNode writer = root.path("job").path("content").path("writer");

                assertThat(reader.path("name").asString()).isEqualTo(readerType.getReaderPlugin());
                assertThat(writer.path("name").asString()).isEqualTo(writerType.getWriterPlugin());
                assertThat(root.path("job").path("setting").path("speed").path("channel").asInt()).isEqualTo(4);
                assertThat(writer.path("parameter").path("writeMode").asString()).isEqualTo("insert");
                assertThat(reader.path("parameter").path("password").asString()).doesNotStartWith("ENC:");

                if (readerType == DatabaseType.ORACLE) {
                    assertThat(reader.path("parameter").path("session").size()).isGreaterThanOrEqualTo(4);
                }
            }
        }
    }

    @Test
    void oracleWriterShouldSupportInsertAndUpdateModesAndRejectReplace() {
        SingleBuildRequest req = new SingleBuildRequest();
        req.setReaderTable("users");
        req.setWriterTable("dim_users");
        req.setWriteMode("update(id)");

        String json = generatorService.generateJobJson(
                datasources.get(DatabaseType.POSTGRESQL),
                datasources.get(DatabaseType.ORACLE),
                req
        );
        JsonNode writerParam = objectMapper.readTree(json).path("job").path("content").path("writer").path("parameter");
        assertThat(writerParam.path("writeMode").asString()).isEqualTo("update(id)");

        req.setWriteMode("replace");
        assertThatThrownBy(() -> generatorService.generateJobJson(
                datasources.get(DatabaseType.MYSQL),
                datasources.get(DatabaseType.ORACLE),
                req
        )).isInstanceOf(BusinessException.class)
                .hasMessageContaining("不支持 writeMode");
    }

    @Test
    void querySqlModeShouldOmitTableColumnAndWhere() {
        SingleBuildRequest req = new SingleBuildRequest();
        req.setQuerySql("SELECT id, name FROM users WHERE status = 1");
        req.setWriterTable("target_users");
        req.setWriterColumns(List.of("id", "name"));

        String json = generatorService.generateJobJson(
                datasources.get(DatabaseType.ORACLE),
                datasources.get(DatabaseType.POSTGRESQL),
                req
        );

        JsonNode readerParam = objectMapper.readTree(json).path("job").path("content").path("reader").path("parameter");
        assertThat(readerParam.has("column")).isFalse();
        assertThat(readerParam.has("where")).isFalse();
        assertThat(readerParam.path("connection").has("table")).isFalse();
        assertThat(readerParam.path("connection").path("querySql").get(0).asString())
                .isEqualTo("SELECT id, name FROM users WHERE status = 1");
    }

    private JobJdbcDatasource ds(String type, String url, String user, String plainPwd) {
        JobJdbcDatasource ds = new JobJdbcDatasource();
        ds.setDatasource(type);
        ds.setJdbcUrl(url);
        ds.setJdbcUsername(user);
        ds.setJdbcPassword(cryptoUtil.encrypt(plainPwd));
        return ds;
    }
}

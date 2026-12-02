package com.addax.executor.addax;

import com.addax.executor.addax.builder.AddaxReaderBuilder;
import com.addax.executor.addax.builder.AddaxWriterBuilder;
import com.addax.executor.common.AesCryptoUtil;
import com.addax.executor.common.BusinessException;
import com.addax.executor.dto.SingleBuildRequest;
import com.addax.executor.entity.JobJdbcDatasource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AddaxJsonGeneratorService {

    private final Map<DatabaseType, AddaxReaderBuilder> readerBuilders = new EnumMap<>(DatabaseType.class);
    private final Map<DatabaseType, AddaxWriterBuilder> writerBuilders = new EnumMap<>(DatabaseType.class);
    private final AesCryptoUtil aesCryptoUtil;
    private final ObjectMapper objectMapper;

    public AddaxJsonGeneratorService(
            List<AddaxReaderBuilder> readers,
            List<AddaxWriterBuilder> writers,
            AesCryptoUtil aesCryptoUtil,
            ObjectMapper objectMapper) {
        readers.forEach(r -> readerBuilders.put(r.supportType(), r));
        writers.forEach(w -> writerBuilders.put(w.supportType(), w));
        this.aesCryptoUtil = aesCryptoUtil;
        this.objectMapper = objectMapper;
    }

    public String generateJobJson(
            JobJdbcDatasource readerDs,
            JobJdbcDatasource writerDs,
            SingleBuildRequest request) {
        DatabaseType readerType = DatabaseType.fromCode(readerDs.getDatasource());
        DatabaseType writerType = DatabaseType.fromCode(writerDs.getDatasource());

        AddaxReaderBuilder readerBuilder = readerBuilders.get(readerType);
        AddaxWriterBuilder writerBuilder = writerBuilders.get(writerType);
        if (readerBuilder == null || writerBuilder == null) {
            throw new BusinessException("未找到对应数据库的 Addax 插件构建器");
        }

        String readerPlainPwd = aesCryptoUtil.decrypt(readerDs.getJdbcPassword());
        String writerPlainPwd = aesCryptoUtil.decrypt(writerDs.getJdbcPassword());

        Map<String, Object> readerNode = readerBuilder.build(readerDs, readerPlainPwd, request);
        Map<String, Object> writerNode = writerBuilder.build(writerDs, writerPlainPwd, request);

        Map<String, Object> speed = new LinkedHashMap<>();
        speed.put("channel", request.getChannel() != null && request.getChannel() > 0 ? request.getChannel() : 3);
        speed.put("byte", request.getByteSpeed() != null ? request.getByteSpeed() : -1L);

        Map<String, Object> errorLimit = new LinkedHashMap<>();
        errorLimit.put("record", request.getErrorRecordLimit() != null && request.getErrorRecordLimit() >= 0
                ? request.getErrorRecordLimit() : 0);
        errorLimit.put("percentage", request.getErrorPercentageLimit() != null && request.getErrorPercentageLimit() >= 0
                ? request.getErrorPercentageLimit() : 0.02);

        Map<String, Object> setting = new LinkedHashMap<>();
        setting.put("speed", speed);
        setting.put("errorLimit", errorLimit);

        Map<String, Object> content = new LinkedHashMap<>();
        content.put("reader", readerNode);
        content.put("writer", writerNode);

        Map<String, Object> job = new LinkedHashMap<>();
        job.put("setting", setting);
        job.put("content", content);

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("job", job);

        return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(root);
    }

    public String validateAndFormatJson(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            throw new BusinessException("job_json 不能为空");
        }
        try {
            JsonNode root = objectMapper.readTree(rawJson);
            JsonNode job = root.path("job");
            if (job.isMissingNode() || !job.isObject()) {
                throw new BusinessException("Addax JSON 缺少顶层 job 对象");
            }
            JsonNode content = job.path("content");
            JsonNode contentItem = content.isArray() && !content.isEmpty() ? content.get(0) : content;
            if (contentItem == null || contentItem.isMissingNode()
                    || contentItem.path("reader").path("name").asString("").isBlank()
                    || contentItem.path("writer").path("name").asString("").isBlank()) {
                throw new BusinessException("Addax JSON 必须包含有效的 job.content.reader.name 与 writer.name");
            }
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(root);
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException("job_json 格式不合法: " + ex.getMessage());
        }
    }

    public String[] extractPlugins(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return new String[]{"", ""};
        }
        try {
            JsonNode content = objectMapper.readTree(rawJson).path("job").path("content");
            JsonNode item = content.isArray() && !content.isEmpty() ? content.get(0) : content;
            if (item == null || item.isMissingNode()) {
                return new String[]{"", ""};
            }
            return new String[]{
                    item.path("reader").path("name").asString(""),
                    item.path("writer").path("name").asString("")
            };
        } catch (Exception ignored) {
            return new String[]{"", ""};
        }
    }
}

package com.addax.executor.controller;

import com.addax.executor.common.ApiResponse;
import com.addax.executor.common.PageResult;
import com.addax.executor.dto.ColumnMetaDto;
import com.addax.executor.dto.DatasourceTestResult;
import com.addax.executor.entity.JobJdbcDatasource;
import com.addax.executor.service.DatasourceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/datasources")
@RequiredArgsConstructor
public class DatasourceController {

    private final DatasourceService datasourceService;

    @GetMapping
    public ApiResponse<PageResult<JobJdbcDatasource>> page(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String datasource) {
        return ApiResponse.ok(datasourceService.page(page, size, keyword, datasource));
    }

    @GetMapping("/all")
    public ApiResponse<List<JobJdbcDatasource>> listAll(@RequestParam(required = false) String datasource) {
        return ApiResponse.ok(datasourceService.listAllEnabled(datasource));
    }

    @GetMapping("/{id}")
    public ApiResponse<JobJdbcDatasource> getById(@PathVariable Long id) {
        return ApiResponse.ok(datasourceService.getByIdMasked(id));
    }

    @PostMapping
    public ApiResponse<JobJdbcDatasource> create(@RequestBody JobJdbcDatasource ds) {
        return ApiResponse.ok(datasourceService.create(ds));
    }

    @PutMapping("/{id}")
    public ApiResponse<JobJdbcDatasource> update(@PathVariable Long id, @RequestBody JobJdbcDatasource ds) {
        return ApiResponse.ok(datasourceService.update(id, ds));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        datasourceService.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/test")
    public ApiResponse<DatasourceTestResult> testConnection(@RequestBody JobJdbcDatasource payload) {
        return ApiResponse.ok(datasourceService.testConnection(payload));
    }

    @PostMapping("/{id}/test")
    public ApiResponse<DatasourceTestResult> testById(@PathVariable Long id) {
        JobJdbcDatasource payload = new JobJdbcDatasource();
        payload.setId(id);
        return ApiResponse.ok(datasourceService.testConnection(payload));
    }

    @GetMapping("/{id}/schemas")
    public ApiResponse<List<String>> schemas(@PathVariable Long id) {
        return ApiResponse.ok(datasourceService.listSchemas(id));
    }

    @GetMapping("/{id}/tables")
    public ApiResponse<List<String>> tables(
            @PathVariable Long id,
            @RequestParam(required = false) String schema) {
        return ApiResponse.ok(datasourceService.listTables(id, schema));
    }

    @GetMapping("/{id}/columns")
    public ApiResponse<List<ColumnMetaDto>> columns(
            @PathVariable Long id,
            @RequestParam(required = false) String schema,
            @RequestParam String table) {
        return ApiResponse.ok(datasourceService.listColumns(id, schema, table));
    }

    @PostMapping("/{id}/parse-sql-columns")
    public ApiResponse<List<ColumnMetaDto>> parseSqlColumns(
            @PathVariable Long id,
            @RequestBody java.util.Map<String, String> body) {
        return ApiResponse.ok(datasourceService.parseSqlColumns(id, body.get("querySql")));
    }
}

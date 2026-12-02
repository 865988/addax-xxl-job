package com.addax.executor.controller;

import com.addax.executor.common.ApiResponse;
import com.addax.executor.common.PageResult;
import com.addax.executor.entity.JobTemplate;
import com.addax.executor.service.JobTemplateService;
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
@RequestMapping("/api/templates")
@RequiredArgsConstructor
public class JobTemplateController {

    private final JobTemplateService templateService;

    @GetMapping
    public ApiResponse<PageResult<JobTemplate>> page(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer projectId,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(templateService.page(page, size, projectId, keyword));
    }

    @GetMapping("/all")
    public ApiResponse<List<JobTemplate>> listAll(@RequestParam(required = false) Integer projectId) {
        return ApiResponse.ok(templateService.listAll(projectId));
    }

    @GetMapping("/{id}")
    public ApiResponse<JobTemplate> getById(@PathVariable Integer id) {
        return ApiResponse.ok(templateService.getById(id));
    }

    @PostMapping
    public ApiResponse<JobTemplate> create(@RequestBody JobTemplate template) {
        return ApiResponse.ok(templateService.create(template));
    }

    @PutMapping("/{id}")
    public ApiResponse<JobTemplate> update(@PathVariable Integer id, @RequestBody JobTemplate template) {
        return ApiResponse.ok(templateService.update(id, template));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Integer id) {
        templateService.delete(id);
        return ApiResponse.ok();
    }
}

package com.addax.executor.controller;

import com.addax.executor.common.ApiResponse;
import com.addax.executor.common.PageResult;
import com.addax.executor.entity.JobProject;
import com.addax.executor.service.ProjectService;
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
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    @GetMapping
    public ApiResponse<PageResult<JobProject>> page(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer flag) {
        return ApiResponse.ok(projectService.page(page, size, keyword, flag));
    }

    @GetMapping("/all")
    public ApiResponse<List<JobProject>> listAll() {
        return ApiResponse.ok(projectService.listAllActive());
    }

    @PostMapping
    public ApiResponse<JobProject> create(@RequestBody JobProject project) {
        return ApiResponse.ok(projectService.create(project));
    }

    @PutMapping("/{id}")
    public ApiResponse<JobProject> update(@PathVariable Integer id, @RequestBody JobProject project) {
        return ApiResponse.ok(projectService.update(id, project));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Integer id) {
        projectService.delete(id);
        return ApiResponse.ok();
    }
}

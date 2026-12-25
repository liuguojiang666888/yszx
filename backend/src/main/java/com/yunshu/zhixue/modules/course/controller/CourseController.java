package com.yunshu.zhixue.modules.course.controller;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.course.dto.CourseRequests.CourseCreateRequest;
import com.yunshu.zhixue.modules.course.dto.CourseRequests.CourseUpdateRequest;
import com.yunshu.zhixue.modules.course.dto.CourseRequests.ImportConfirmRequest;
import com.yunshu.zhixue.modules.course.dto.CourseResponses.CourseItem;
import com.yunshu.zhixue.modules.course.dto.CourseResponses.ImportConfirmResponse;
import com.yunshu.zhixue.modules.course.dto.CourseResponses.ImportPreviewResponse;
import com.yunshu.zhixue.modules.course.dto.CourseResponses.StatsResponse;
import com.yunshu.zhixue.modules.course.service.CourseImportService;
import com.yunshu.zhixue.modules.course.service.CourseService;
import com.yunshu.zhixue.security.RequirePermission;
import com.yunshu.zhixue.security.SecurityUtils;
import com.yunshu.zhixue.support.operationlog.OperationLog;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * B 站课程库（A-C01 ~ A-C08，04 §5.4）。
 * 路径前缀 /api/admin/v1；权限码 course:view/add/edit/delete（导入三接口统一 course:add）。
 */
@RestController
@RequestMapping("/api/admin/v1/courses")
@RequiredArgsConstructor
public class CourseController {

    private final CourseService courseService;
    private final CourseImportService courseImportService;

    /** A-C01 统计卡 3 项 + 学科字典 */
    @GetMapping("/stats")
    @RequirePermission("course:view")
    public ApiResponse<StatsResponse> stats() {
        return ApiResponse.ok(courseService.stats());
    }

    /** A-C02 列表（keyword/subjectId/source 筛选，导入批次排序在前） */
    @GetMapping
    @RequirePermission("course:view")
    public ApiResponse<PageResult<CourseItem>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) Integer source,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(courseService.list(keyword, subjectId, source, page, pageSize));
    }

    /** A-C03 新增课程（bvid 同库唯一 → 30001） */
    @PostMapping
    @RequirePermission("course:add")
    @OperationLog(value = "新增", targetType = "课程", targetName = "#request.name")
    public ApiResponse<Void> create(@Valid @RequestBody CourseCreateRequest request) {
        courseService.create(request);
        return ApiResponse.ok();
    }

    /** A-C04 编辑课程（PUT 全量覆盖；subjectIds 缺省=不修改、[]=清空） */
    @PutMapping("/{id}")
    @RequirePermission("course:edit")
    @OperationLog(value = "修改", targetType = "课程", targetName = "#request.name")
    public ApiResponse<Void> update(@PathVariable Long id,
                                    @Valid @RequestBody CourseUpdateRequest request) {
        courseService.update(id, request);
        return ApiResponse.ok();
    }

    /** A-C05 删除课程（被路线引用 → 30007） */
    @DeleteMapping("/{id}")
    @RequirePermission("course:delete")
    @OperationLog(value = "删除", targetType = "课程", targetName = "#id")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        courseService.delete(id);
        return ApiResponse.ok();
    }

    /** A-C06 批量导入①：上传 Excel 预览（任一行无效 → 400 + 30005 + fileErrors） */
    @PostMapping(value = "/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RequirePermission("course:add")
    public ApiResponse<ImportPreviewResponse> importPreview(
            @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(courseImportService.preview(file,
                SecurityUtils.requireUser().getId()));
    }

    /** A-C07 批量导入②：携带预览 token 单事务入库并消费 token */
    @PostMapping("/import/confirm")
    @RequirePermission("course:add")
    public ApiResponse<ImportConfirmResponse> importConfirm(
            @Valid @RequestBody ImportConfirmRequest request) {
        return ApiResponse.ok(courseImportService.confirm(request.getPreviewToken(),
                SecurityUtils.requireUser().getId()));
    }

    /** A-C08 下载导入模板（同步文件流，§2.10 RFC 5987） */
    @GetMapping(value = "/import/template", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @RequirePermission("course:add")
    public void importTemplate(HttpServletResponse response) throws IOException {
        byte[] content = courseImportService.buildTemplate();
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition",
                CourseImportService.templateContentDisposition());
        response.setContentLength(content.length);
        response.getOutputStream().write(content);
        response.getOutputStream().flush();
    }
}

package com.yunshu.zhixue.modules.system.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.system.dto.SystemDtos.LogRow;
import com.yunshu.zhixue.modules.system.service.OperationLogService;
import com.yunshu.zhixue.security.RequirePermission;
import com.yunshu.zhixue.support.operationlog.OperationLogRecorder;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

/**
 * 操作日志（A-G01 ~ A-G04，04 §5.11）；权限码 system:log_view。
 */
@RestController
@RequestMapping("/api/admin/v1/logs")
@RequiredArgsConstructor
public class SystemLogController {

    private final OperationLogService operationLogService;
    private final OperationLogRecorder operationLogRecorder;

    /** A-G01 列表（operationType 传 7 组中文标签，后端展开为 action IN） */
    @GetMapping
    @RequirePermission("system:log_view")
    public ApiResponse<PageResult<LogRow>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String operationType,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate endDate,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long pageSize) {
        IPage<LogRow> result = operationLogService.list(keyword, operationType, startDate, endDate, page, pageSize);
        return ApiResponse.ok(PageResult.of(result));
    }

    /** A-G02 详情 */
    @GetMapping("/{id}")
    @RequirePermission("system:log_view")
    public ApiResponse<LogRow> detail(@PathVariable Long id) {
        return ApiResponse.ok(operationLogService.detail(id));
    }

    /** A-G03 导出 CSV（全量、带 BOM、RFC 5987 文件名；导出动作本身留痕） */
    @GetMapping("/export")
    @RequirePermission("system:log_view")
    public ResponseEntity<byte[]> export() {
        OperationLogService.ExportResult result = operationLogService.exportAll();
        // 埋点（04 §5.11：导出计入范围；不经注解——GET 查询不埋点，导出单独显式记录）
        operationLogRecorder.record("导出", "操作日志", "全部日志");
        String encoded = "filename*=UTF-8''" + urlEncode(result.fileName());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; " + encoded)
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(result.content());
    }

    /** A-G04 清空日志（物理删除 + 留痕 1 条，X7；清空动作不经注解防重复记录） */
    @DeleteMapping
    @RequirePermission("system:log_view")
    public ApiResponse<Void> clear() {
        operationLogService.clear();
        return ApiResponse.ok();
    }

    private String urlEncode(String value) {
        try {
            return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8)
                    .replace("+", "%20");
        } catch (Exception e) {
            return "export.csv";
        }
    }
}

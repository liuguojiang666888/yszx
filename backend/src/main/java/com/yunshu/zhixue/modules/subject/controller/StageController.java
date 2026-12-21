package com.yunshu.zhixue.modules.subject.controller;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.StageCreateRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.StageSortRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.StageStatusRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.StageUpdateRequest;
import com.yunshu.zhixue.modules.subject.service.SubjectService;
import com.yunshu.zhixue.security.RequirePermission;
import com.yunshu.zhixue.support.operationlog.OperationLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 阶段管理（A-S07 ~ A-S11，04 §5.3）：路径挂于 /subjects/{subjectId}/stages 下。
 * 阶段随学科权限点（D4-5）：add/edit/delete 同 subject:*；写操作记操作日志。
 */
@RestController
@RequestMapping("/api/admin/v1/subjects")
@RequiredArgsConstructor
public class StageController {

    private final SubjectService subjectService;

    /** A-S07 新增阶段（同学科内名称唯一 30001；sortOrder 自动排该学科末尾） */
    @PostMapping("/{subjectId}/stages")
    @RequirePermission("subject:add")
    @OperationLog(value = "新增", targetType = "阶段", targetName = "#request.name")
    public ApiResponse<Void> create(@PathVariable Long subjectId,
                                    @Valid @RequestBody StageCreateRequest request) {
        subjectService.createStage(subjectId, request);
        return ApiResponse.ok();
    }

    /** A-S08 编辑阶段 */
    @PutMapping("/{subjectId}/stages/{id}")
    @RequirePermission("subject:edit")
    @OperationLog(value = "修改", targetType = "阶段", targetName = "#request.name")
    public ApiResponse<Void> update(@PathVariable Long subjectId,
                                    @PathVariable Long id,
                                    @Valid @RequestBody StageUpdateRequest request) {
        subjectService.updateStage(subjectId, id, request);
        return ApiResponse.ok();
    }

    /** A-S09 阶段上移/下移（同学科内逐次移动一格，首/末位空操作） */
    @PutMapping("/{subjectId}/stages/sort")
    @RequirePermission("subject:edit")
    @OperationLog(value = "修改", targetType = "阶段", targetName = "'阶段排序'")
    public ApiResponse<Void> sort(@PathVariable Long subjectId,
                                  @Valid @RequestBody StageSortRequest request) {
        subjectService.sortStage(subjectId, request);
        return ApiResponse.ok();
    }

    /** A-S10 阶段启用/停用（status：1 启用 / 0 禁用） */
    @PutMapping("/{subjectId}/stages/{id}/status")
    @RequirePermission("subject:edit")
    @OperationLog(value = "禁用启用", targetType = "阶段", targetName = "#id")
    public ApiResponse<Void> updateStatus(@PathVariable Long subjectId,
                                          @PathVariable Long id,
                                          @Valid @RequestBody StageStatusRequest request) {
        subjectService.updateStageStatus(subjectId, id, request);
        return ApiResponse.ok();
    }

    /** A-S11 删除阶段（逻辑删除；下有未删除题目 → 30007 并提示题目数） */
    @DeleteMapping("/{subjectId}/stages/{id}")
    @RequirePermission("subject:delete")
    @OperationLog(value = "删除", targetType = "阶段", targetName = "#id")
    public ApiResponse<Void> delete(@PathVariable Long subjectId, @PathVariable Long id) {
        subjectService.deleteStage(subjectId, id);
        return ApiResponse.ok();
    }
}

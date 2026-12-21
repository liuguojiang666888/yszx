package com.yunshu.zhixue.modules.subject.controller;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.SubjectCreateRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.SubjectSortRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.SubjectUpdateRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectResponses.StatsResponse;
import com.yunshu.zhixue.modules.subject.dto.SubjectResponses.SubjectCard;
import com.yunshu.zhixue.modules.subject.service.SubjectService;
import com.yunshu.zhixue.security.RequirePermission;
import com.yunshu.zhixue.support.operationlog.OperationLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 学科管理（A-S01 ~ A-S06，04 §5.3）。
 * 路径前缀 /api/admin/v1；权限码 subject:view/add/edit/delete（阶段随学科权限点，D4-5）。
 */
@RestController
@RequestMapping("/api/admin/v1/subjects")
@RequiredArgsConstructor
public class SubjectController {

    private final SubjectService subjectService;

    /** A-S01 统计卡 4（总学科数/有阶段学科/阶段总数/题目总数，宽口径） */
    @GetMapping("/stats")
    @RequirePermission("subject:view")
    public ApiResponse<StatsResponse> stats() {
        return ApiResponse.ok(subjectService.stats());
    }

    /** A-S02 学科卡片列表（含全部未删除阶段，按 sortOrder asc、id asc） */
    @GetMapping
    @RequirePermission("subject:view")
    public ApiResponse<List<SubjectCard>> list() {
        return ApiResponse.ok(subjectService.listCards());
    }

    /** A-S03 新增学科（名称唯一 30001；sortOrder 自动排末尾） */
    @PostMapping
    @RequirePermission("subject:add")
    @OperationLog(value = "新增", targetType = "学科", targetName = "#request.name")
    public ApiResponse<Void> create(@Valid @RequestBody SubjectCreateRequest request) {
        subjectService.create(request);
        return ApiResponse.ok();
    }

    /** A-S04 编辑学科 */
    @PutMapping("/{id}")
    @RequirePermission("subject:edit")
    @OperationLog(value = "修改", targetType = "学科", targetName = "#request.name")
    public ApiResponse<Void> update(@PathVariable Long id,
                                    @Valid @RequestBody SubjectUpdateRequest request) {
        subjectService.update(id, request);
        return ApiResponse.ok();
    }

    /** A-S05 上移/下移（首/末位空操作，仍返回 code=0） */
    @PutMapping("/sort")
    @RequirePermission("subject:edit")
    @OperationLog(value = "修改", targetType = "学科", targetName = "'学科排序'")
    public ApiResponse<Void> sort(@Valid @RequestBody SubjectSortRequest request) {
        subjectService.sort(request);
        return ApiResponse.ok();
    }

    /** A-S06 删除学科（逻辑删除；存在阶段/题目/课程/路线关联 → 30007） */
    @DeleteMapping("/{id}")
    @RequirePermission("subject:delete")
    @OperationLog(value = "删除", targetType = "学科", targetName = "#id")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        subjectService.delete(id);
        return ApiResponse.ok();
    }
}

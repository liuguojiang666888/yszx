package com.yunshu.zhixue.modules.stats;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.stats.dto.DashboardDtos.DistributionItem;
import com.yunshu.zhixue.modules.stats.dto.DashboardDtos.GrowthPoint;
import com.yunshu.zhixue.modules.stats.dto.DashboardDtos.OverviewResponse;
import com.yunshu.zhixue.modules.system.dto.SystemDtos.LogRow;
import com.yunshu.zhixue.modules.system.service.OperationLogService;
import com.yunshu.zhixue.security.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 数据看板（A-D01 ~ A-D04，04 §5.2）；权限码 dashboard:view。
 * A-D04 最近活动复用操作日志查询（不缓存）。
 */
@RestController
@RequestMapping("/api/admin/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;
    private final OperationLogService operationLogService;

    /** A-D01 统计卡概览（Redis 热点缓存 5min） */
    @GetMapping("/overview")
    @RequirePermission("dashboard:view")
    public ApiResponse<OverviewResponse> overview() {
        return ApiResponse.ok(dashboardService.overview());
    }

    /** A-D02 用户增长曲线（range：7/30/90，逐日累计） */
    @GetMapping("/user-growth")
    @RequirePermission("dashboard:view")
    public ApiResponse<List<GrowthPoint>> userGrowth(
            @RequestParam(defaultValue = "7") int range) {
        return ApiResponse.ok(dashboardService.userGrowth(range));
    }

    /** A-D03 题目学科分布 */
    @GetMapping("/question-distribution")
    @RequirePermission("dashboard:view")
    public ApiResponse<List<DistributionItem>> questionDistribution() {
        return ApiResponse.ok(dashboardService.questionDistribution());
    }

    /** A-D04 最近活动（复用日志列表，不缓存） */
    @GetMapping("/recent-activities")
    @RequirePermission("dashboard:view")
    public ApiResponse<PageResult<LogRow>> recentActivities(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "5") long pageSize) {
        return ApiResponse.ok(PageResult.of(
                operationLogService.list(null, null, null, null, page, pageSize)));
    }
}

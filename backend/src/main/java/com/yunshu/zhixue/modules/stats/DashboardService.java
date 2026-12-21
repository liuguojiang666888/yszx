package com.yunshu.zhixue.modules.stats;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.util.TimeConverter;
import com.yunshu.zhixue.modules.stats.dto.DashboardDtos.DistributionItem;
import com.yunshu.zhixue.modules.stats.dto.DashboardDtos.GrowthPoint;
import com.yunshu.zhixue.modules.stats.dto.DashboardDtos.OverviewResponse;
import com.yunshu.zhixue.modules.stats.dto.DashboardDtos.StatItem;
import com.yunshu.zhixue.modules.stats.mapper.DashboardMapper;
import com.yunshu.zhixue.modules.stats.mapper.DashboardMapper.DailyCount;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 数据看板（A-D01 ~ A-D03，04 §5.2）。
 * A-D01 概览读 Redis 热点缓存 5 分钟（02 §2.5 D22）；A-D04 最近活动不缓存（复用日志查询）。
 * 日期口径均为北京（Asia/Shanghai），存储 UTC（04 §2.11、D17）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    /** A-D01 概览缓存键（TTL 5min） */
    private static final String KEY_OVERVIEW_CACHE = "stats:dashboard:overview";
    private static final Duration OVERVIEW_CACHE_TTL = Duration.ofMinutes(5);

    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final DashboardMapper dashboardMapper;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    /** A-D01 统计卡概览（含今日/较昨日趋势，热点缓存 5min） */
    public OverviewResponse overview() {
        String cached = redisTemplate.opsForValue().get(KEY_OVERVIEW_CACHE);
        if (cached != null) {
            try {
                return objectMapper.readValue(cached, OverviewResponse.class);
            } catch (Exception e) {
                log.warn("看板概览缓存解析失败，重新计算：{}", e.getMessage());
            }
        }

        LocalDateTime todayStartUtc = TimeConverter.displayDayStartToUtc(
                LocalDate.now(DISPLAY_ZONE).atStartOfDay());

        long subjectCount = dashboardMapper.countSubjects();
        long subjectToday = dashboardMapper.countSubjectsSince(todayStartUtc);

        long questionCount = dashboardMapper.countQuestions();
        long questionToday = dashboardMapper.countQuestionsSince(todayStartUtc);

        long studentCount = dashboardMapper.countStudents();
        long studentToday = dashboardMapper.countStudentsSince(todayStartUtc);
        long studentYesterday = studentCount - studentToday;
        double growthRate = studentYesterday > 0 ? studentToday * 100.0 / studentYesterday : 0;

        long interviewCount = dashboardMapper.countInterviews();
        long interviewToday = dashboardMapper.countInterviewsSince(todayStartUtc);

        List<StatItem> stats = List.of(
                new StatItem("subject", "学科数量", subjectCount,
                        subjectToday + " 新增", direction(subjectToday)),
                new StatItem("question", "题目数量", questionCount,
                        questionToday + " 新增", direction(questionToday)),
                new StatItem("student", "注册用户", studentCount,
                        String.format("%.1f%% 较昨日", growthRate), direction(growthRate)),
                new StatItem("interview", "AI面试次数", interviewCount,
                        interviewToday + " 今日", direction(interviewToday)));

        OverviewResponse response = new OverviewResponse(stats);
        try {
            redisTemplate.opsForValue().set(KEY_OVERVIEW_CACHE,
                    objectMapper.writeValueAsString(response), OVERVIEW_CACHE_TTL);
        } catch (Exception e) {
            log.warn("看板概览缓存写入失败：{}", e.getMessage());
        }
        return response;
    }

    /** A-D02 用户增长曲线（近 N 天，逐日累计注册总数，北京日界） */
    public List<GrowthPoint> userGrowth(int range) {
        if (range != 7 && range != 30 && range != 90) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "range 仅支持 7/30/90");
        }
        LocalDate today = LocalDate.now(DISPLAY_ZONE);
        LocalDate startDate = today.minusDays(range - 1L);
        LocalDate endDate = today.plusDays(1);

        LocalDateTime startUtc = TimeConverter.displayDayStartToUtc(startDate.atStartOfDay());
        LocalDateTime endUtc = TimeConverter.displayDayStartToUtc(endDate.atStartOfDay());

        long baseline = dashboardMapper.countStudentsBefore(startUtc);
        Map<LocalDate, Long> dailyNew = dashboardMapper.countStudentsByDay(startUtc, endUtc).stream()
                .collect(Collectors.toMap(DailyCount::getDay, DailyCount::getCnt, (a, b) -> a));

        List<GrowthPoint> points = new ArrayList<>(range);
        long cumulative = baseline;
        for (LocalDate date = startDate; date.isBefore(endDate); date = date.plusDays(1)) {
            cumulative += dailyNew.getOrDefault(date, 0L);
            points.add(new GrowthPoint(date.format(DATE_FORMAT), cumulative));
        }
        return points;
    }

    /** A-D03 题目学科分布（含 0 值学科，前端过滤） */
    public List<DistributionItem> questionDistribution() {
        return dashboardMapper.countQuestionsBySubject().stream()
                .map(row -> new DistributionItem(row.getSubjectId(), row.getSubjectName(),
                        row.getCnt() != null ? row.getCnt() : 0L))
                .collect(Collectors.toList());
    }

    private String direction(double value) {
        if (value > 0) {
            return "up";
        }
        return value < 0 ? "down" : "flat";
    }
}

package com.yunshu.zhixue.modules.course.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.TimeConverter;
import com.yunshu.zhixue.modules.course.dto.CourseRequests.CourseCreateRequest;
import com.yunshu.zhixue.modules.course.dto.CourseRequests.CourseUpdateRequest;
import com.yunshu.zhixue.modules.course.dto.CourseRequests;
import com.yunshu.zhixue.modules.course.dto.CourseResponses.CourseItem;
import com.yunshu.zhixue.modules.course.dto.CourseResponses.DictItem;
import com.yunshu.zhixue.modules.course.dto.CourseResponses.StatsResponse;
import com.yunshu.zhixue.modules.course.entity.Course;
import com.yunshu.zhixue.modules.course.entity.CourseSubject;
import com.yunshu.zhixue.modules.course.mapper.CourseMapper;
import com.yunshu.zhixue.modules.course.mapper.CourseStatsMapper;
import com.yunshu.zhixue.modules.course.mapper.CourseSubjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 课程库管理（A-C01 ~ A-C05，04 §5.4）。
 *
 * <p>学科关系 D3-1：主学科在 course.subject_id（NULL=其他学科），
 * 额外学科在 course_subject（差量对齐，不可先全删再全插）；
 * 列表排序为导入批次在前（sort_order asc）、非导入批次 id 倒序（A-C02）。</p>
 */
@Service
@RequiredArgsConstructor
public class CourseService {

    /** 管理端错误码（04 附录 B） */
    private static final int CODE_BVID_EXISTS = 30001;
    private static final int CODE_HAS_RELATION = 30007;

    private static final int SOURCE_BILIBILI = 1;

    private final CourseMapper courseMapper;
    private final CourseSubjectMapper courseSubjectMapper;
    private final CourseStatsMapper courseStatsMapper;

    // —— A-C01 / A-C02 查询 ——

    /** A-C01 统计卡 3 项 + 学科字典（其他学科不计入关联学科数） */
    public StatsResponse stats() {
        long totalMinutes = courseStatsMapper.sumDurationMinutes();
        List<DictItem> subjects = courseStatsMapper.selectSubjectDict().stream()
                .map(row -> new DictItem(row.getId(), row.getName()))
                .toList();
        return new StatsResponse(
                courseStatsMapper.countCourses(),
                Math.round(totalMinutes / 60.0),
                courseStatsMapper.countRelatedSubjects(),
                subjects);
    }

    /**
     * A-C02 列表（keyword 模糊匹配名称或 BV 号；subjectId=0 其他学科、
     * subjectId&gt;0 宽口径=主学科或 course_subject 关联）。
     * 排序：sort_order 非空升序在前（NULL 排后），NULL 组按 id 倒序（A-C02）。
     */
    public PageResult<CourseItem> list(String keyword, Long subjectId, Integer source,
                                       int page, int pageSize) {
        QueryWrapper<Course> wrapper = new QueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like("name", kw).or().like("bvid", kw));
        }
        if (subjectId != null) {
            if (subjectId == 0L) {
                wrapper.isNull("subject_id");
            } else {
                long sid = subjectId;
                wrapper.and(w -> w.eq("subject_id", sid)
                        .or().inSql("id", "SELECT course_id FROM course_subject"
                                + " WHERE subject_id = " + sid + " AND delete_flag = 0"));
            }
        }
        if (source != null) {
            wrapper.eq("source", source);
        }
        wrapper.orderByAsc("sort_order IS NULL")
                .orderByAsc("sort_order")
                .orderByDesc("id");

        IPage<Course> result = courseMapper.selectPage(new Page<>(page, pageSize), wrapper);
        List<Course> records = result.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(List.of(), result.getTotal(), page, pageSize);
        }
        // 字典与关联学科一次性批量取数，规避 N+1
        Map<Long, String> dict = subjectDict();
        List<Long> ids = records.stream().map(Course::getId).toList();
        Map<Long, List<DictItem>> extras = courseSubjectMapper.selectList(
                        new QueryWrapper<CourseSubject>().in("course_id", ids).eq("delete_flag", 0))
                .stream()
                .collect(Collectors.groupingBy(CourseSubject::getCourseId,
                        Collectors.mapping(cs -> new DictItem(cs.getSubjectId(),
                                dict.get(cs.getSubjectId())), Collectors.toList())));
        return PageResult.of(records.stream()
                .map(course -> toItem(course, dict, extras.getOrDefault(course.getId(), List.of())))
                .toList(), result.getTotal(), (int) result.getCurrent(), (int) result.getSize());
    }

    // —— A-C03 ~ A-C05 写操作 ——

    /** A-C03 新增课程（bvid 同库唯一含已删除行 → 30001） */
    @Transactional
    public void create(CourseCreateRequest request) {
        Course course = buildCourse(new Course(), request);
        course.setSortOrder(null);
        requireBvidAvailable(course.getBvid(), null);
        requireSubjectsExist(course.getSubjectId(), request.getSubjectIds());
        insertCourse(course);
        syncExtraSubjects(course.getId(), normalizeSubjectIds(request.getSubjectIds(),
                course.getSubjectId()));
    }

    /** A-C04 编辑课程（PUT 全量覆盖；subjectIds 缺省/null=不修改、[]=清空） */
    @Transactional
    public void update(Long id, CourseUpdateRequest request) {
        Course course = requireCourse(id);
        requireBvidAvailable(blankToNull(request.getBvid()), id);
        requireSubjectsExist(request.getSubjectId(), request.getSubjectIds());

        course.setName(request.getName().trim());
        course.setSubjectId(request.getSubjectId());
        course.setSource(request.getSource() != null ? request.getSource() : SOURCE_BILIBILI);
        course.setDurationMinutes(request.getDurationMinutes());
        course.setBvid(blankToNull(request.getBvid()));
        course.setCoverUrl(blankToNull(request.getCoverUrl()));
        course.setLink(blankToNull(request.getLink()));
        try {
            // 显式全字段 set：空可选列清空为 NULL（Excel/表单空值即清空，不走 updateById 的 null 跳过）
            courseMapper.update(null, new UpdateWrapper<Course>()
                    .eq("id", id)
                    .set("name", course.getName())
                    .set("subject_id", course.getSubjectId())
                    .set("source", course.getSource())
                    .set("duration_minutes", course.getDurationMinutes())
                    .set("bvid", course.getBvid())
                    .set("cover_url", course.getCoverUrl())
                    .set("link", course.getLink()));
        } catch (DuplicateKeyException e) {
            throw bvidExists();
        }
        if (request.getSubjectIds() != null) {
            syncExtraSubjects(id, normalizeSubjectIds(request.getSubjectIds(),
                    request.getSubjectId()));
        }
    }

    /** A-C05 删除课程（被路线引用 → 30007；关联学科行一并逻辑清理） */
    @Transactional
    public void delete(Long id) {
        requireCourse(id);
        long routeRefCount = courseStatsMapper.countRouteRefsOfCourse(id);
        if (routeRefCount > 0) {
            throw new BizException(CODE_HAS_RELATION, HttpStatus.CONFLICT,
                    "该课程已被 " + routeRefCount + " 条学习路线引用，无法删除");
        }
        courseMapper.deleteById(id);
        courseSubjectMapper.delete(new QueryWrapper<CourseSubject>().eq("course_id", id));
    }

    // —— 公共辅助（A-C06/A-C07 导入复用） ——

    /**
     * 额外学科差量对齐（03 schema 注释：不可先全删再全插，uk_course_subject 不含 delete_flag）：
     * 目标未删行保留、已删行复活、缺失行插入、非目标未删行逻辑删除。
     * targetIds 须已排除主学科与 null。
     */
    @Transactional
    public void syncExtraSubjects(Long courseId, Set<Long> targetIds) {
        List<CourseSubject> existing = courseSubjectMapper.selectList(
                new QueryWrapper<CourseSubject>().eq("course_id", courseId));
        Map<Long, CourseSubject> bySubject = existing.stream()
                .collect(Collectors.toMap(CourseSubject::getSubjectId, Function.identity(),
                        (a, b) -> a));

        Set<Long> remaining = new HashSet<>(targetIds);
        for (Long subjectId : targetIds) {
            CourseSubject row = bySubject.get(subjectId);
            if (row == null) {
                CourseSubject insert = new CourseSubject();
                insert.setCourseId(courseId);
                insert.setSubjectId(subjectId);
                courseSubjectMapper.insert(insert);
            } else if (row.getDeleteFlag() != null && row.getDeleteFlag() == 1) {
                courseSubjectMapper.update(null, new UpdateWrapper<CourseSubject>()
                        .eq("id", row.getId()).set("delete_flag", 0));
            }
        }
        for (CourseSubject row : existing) {
            if ((row.getDeleteFlag() == null || row.getDeleteFlag() == 0)
                    && !remaining.contains(row.getSubjectId())) {
                courseSubjectMapper.update(null, new UpdateWrapper<CourseSubject>()
                        .eq("id", row.getId()).set("delete_flag", 1));
            }
        }
    }

    /** 主学科（可空）与额外学科集合的存在性校验（未删除学科，10000） */
    public void requireSubjectsExist(Long subjectId, List<Long> subjectIds) {
        if (subjectId != null && courseStatsMapper.countSubjectById(subjectId) == 0) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "所属学科不存在");
        }
        if (subjectIds != null) {
            for (Long extraId : subjectIds) {
                if (extraId != null && courseStatsMapper.countSubjectById(extraId) == 0) {
                    throw new BizException(ErrorCode.VALIDATION_FAILED, "关联学科不存在");
                }
            }
        }
    }

    /** BV 号唯一（含已删除行，03 §6）；空值放行 */
    public void requireBvidAvailable(String bvid, Long excludeId) {
        if (bvid == null) {
            return;
        }
        if (!CourseRequests.isValidBvid(bvid)) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "BV号格式不正确");
        }
        if (courseMapper.countBvidIncludingDeleted(bvid, excludeId) > 0) {
            throw bvidExists();
        }
    }

    /** 关联学科目标集：去 null、去主学科、保序去重 */
    public Set<Long> normalizeSubjectIds(List<Long> subjectIds, Long primarySubjectId) {
        Set<Long> target = new LinkedHashSet<>();
        if (subjectIds != null) {
            for (Long id : subjectIds) {
                if (id != null && !Objects.equals(id, primarySubjectId)) {
                    target.add(id);
                }
            }
        }
        return target;
    }

    // —— 私有方法 ——

    private Course requireCourse(Long id) {
        Course course = courseMapper.selectById(id);
        if (course == null || (course.getDeleteFlag() != null && course.getDeleteFlag() == 1)) {
            throw new BizException(ErrorCode.NOT_FOUND, "课程不存在");
        }
        return course;
    }

    private Course buildCourse(Course course, CourseCreateRequest request) {
        course.setName(request.getName().trim());
        course.setSubjectId(request.getSubjectId());
        course.setSource(request.getSource() != null ? request.getSource() : SOURCE_BILIBILI);
        course.setDurationMinutes(request.getDurationMinutes());
        course.setBvid(blankToNull(request.getBvid()));
        course.setCoverUrl(blankToNull(request.getCoverUrl()));
        course.setLink(blankToNull(request.getLink()));
        return course;
    }

    private void insertCourse(Course course) {
        try {
            courseMapper.insert(course);
        } catch (DuplicateKeyException e) {
            throw bvidExists();
        }
    }

    private BizException bvidExists() {
        return new BizException(CODE_BVID_EXISTS, HttpStatus.CONFLICT, "BV号已存在");
    }

    /** 列表行组装（dict / extras 由调用方批量准备） */
    private CourseItem toItem(Course course, Map<Long, String> dict, List<DictItem> extra) {
        String subjectName = course.getSubjectId() != null ? dict.get(course.getSubjectId()) : null;
        List<DictItem> extras = extra.stream()
                .filter(item -> item.getName() != null)
                .toList();
        return new CourseItem(course.getId(), course.getName(), course.getSubjectId(),
                subjectName, extras, course.getSource(), course.getDurationMinutes(),
                course.getBvid(), course.getCoverUrl(), course.getLink(),
                course.getSortOrder(), TimeConverter.toDisplay(course.getCreatedAt()));
    }

    private Map<Long, String> subjectDict() {
        return courseStatsMapper.selectSubjectDict().stream()
                .collect(Collectors.toMap(CourseStatsMapper.IdName::getId,
                        CourseStatsMapper.IdName::getName, (a, b) -> a, LinkedHashMap::new));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

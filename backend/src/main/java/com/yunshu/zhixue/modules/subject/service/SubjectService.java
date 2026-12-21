package com.yunshu.zhixue.modules.subject.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.StageCreateRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.StageSortRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.StageStatusRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.StageUpdateRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.SubjectCreateRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.SubjectSortRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectRequests.SubjectUpdateRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectResponses.StageItem;
import com.yunshu.zhixue.modules.subject.dto.SubjectResponses.StatsResponse;
import com.yunshu.zhixue.modules.subject.dto.SubjectResponses.SubjectCard;
import com.yunshu.zhixue.modules.subject.entity.Stage;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.StageMapper;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import com.yunshu.zhixue.modules.subject.mapper.SubjectStatsMapper;
import com.yunshu.zhixue.modules.subject.mapper.SubjectStatsMapper.IdCount;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 学科与阶段管理（A-S01 ~ A-S11，04 §5.3）。
 *
 * <p>统计为宽口径（只排除逻辑删除，不按 status 过滤）；名称唯一 = 删除后占位（03 §6）；
 * 删除保护见 A-S06（阶段/题目/课程/路线）与 A-S11（题目），错误码 30007。</p>
 */
@Service
@RequiredArgsConstructor
public class SubjectService {

    /** 管理端错误码（04 附录 B） */
    private static final int CODE_NAME_EXISTS = 30001;
    private static final int CODE_HAS_RELATION = 30007;

    private static final String MOVE_UP = "up";
    private static final String MOVE_DOWN = "down";

    private final SubjectMapper subjectMapper;
    private final StageMapper stageMapper;
    private final SubjectStatsMapper subjectStatsMapper;

    // —— A-S01 / A-S02 查询 ——

    /** A-S01 统计卡 4 项（宽口径） */
    public StatsResponse stats() {
        return new StatsResponse(
                (int) subjectStatsMapper.countSubjects(),
                (int) subjectStatsMapper.countHasStageSubjects(),
                (int) subjectStatsMapper.countStages(),
                (int) subjectStatsMapper.countQuestions());
    }

    /** A-S02 学科卡片列表（聚合查询分段取数，不逐学科循环查计数，规避 N+1） */
    public List<SubjectCard> listCards() {
        List<Subject> subjects = subjectMapper.selectList(new QueryWrapper<Subject>()
                .orderByAsc("sort_order")
                .orderByAsc("id"));
        if (subjects.isEmpty()) {
            return List.of();
        }

        Map<Long, Long> courseCounts = toCountMap(subjectStatsMapper.countCoursesBySubject());
        Map<Long, Long> routeCounts = toCountMap(subjectStatsMapper.countRoutesBySubject());
        Map<Long, Long> subjectQuestionCounts = toCountMap(subjectStatsMapper.countQuestionsBySubject());

        List<Stage> stages = stageMapper.selectList(new QueryWrapper<Stage>()
                .in("subject_id", subjects.stream().map(Subject::getId).toList())
                .orderByAsc("sort_order")
                .orderByAsc("id"));
        Map<Long, Long> stageQuestionCounts = toCountMap(subjectStatsMapper.countQuestionsByStage());

        Map<Long, List<StageItem>> stagesBySubject = new LinkedHashMap<>();
        for (Stage stage : stages) {
            stagesBySubject.computeIfAbsent(stage.getSubjectId(), key -> new ArrayList<>())
                    .add(new StageItem(stage.getId(), stage.getName(), stage.getIcon(),
                            stage.getSortOrder(), stage.getStatus(),
                            stageQuestionCounts.getOrDefault(stage.getId(), 0L)));
        }

        return subjects.stream()
                .map(subject -> new SubjectCard(
                        subject.getId(), subject.getName(), subject.getIcon(),
                        subject.getDescription(), subject.getThemeColor(), subject.getSortOrder(),
                        courseCounts.getOrDefault(subject.getId(), 0L),
                        routeCounts.getOrDefault(subject.getId(), 0L),
                        subjectQuestionCounts.getOrDefault(subject.getId(), 0L),
                        stagesBySubject.getOrDefault(subject.getId(), List.of())))
                .toList();
    }

    // —— A-S03 ~ A-S06 学科写操作 ——

    /** A-S03 新增学科（名称唯一含已删除行 30001；sortOrder 自动排末尾） */
    @Transactional
    public void create(SubjectCreateRequest request) {
        String name = request.getName().trim();
        requireSubjectNameAvailable(name, null);

        Subject subject = new Subject();
        subject.setName(name);
        subject.setIcon(request.getIcon().trim());
        subject.setDescription(request.getDescription().trim());
        subject.setThemeColor(request.getThemeColor().trim());
        subject.setSortOrder(subjectMapper.selectNextSortOrder());
        insertSubject(subject);
    }

    /** A-S04 编辑学科（名称唯一口径同 A-S03，排除自身） */
    @Transactional
    public void update(Long id, SubjectUpdateRequest request) {
        Subject subject = requireSubject(id);
        String name = request.getName().trim();
        requireSubjectNameAvailable(name, id);

        subject.setName(name);
        subject.setIcon(request.getIcon().trim());
        subject.setDescription(request.getDescription().trim());
        subject.setThemeColor(request.getThemeColor().trim());
        try {
            subjectMapper.updateById(subject);
        } catch (DuplicateKeyException e) {
            throw nameExists("学科名称已存在");
        }
    }

    /** A-S05 学科上移/下移（全序列按 (sortOrder, id) 交换后重排 1..n；首/末位为空操作） */
    @Transactional
    public void sort(SubjectSortRequest request) {
        requireSubject(request.getId());
        List<Subject> ordered = subjectMapper.selectList(new QueryWrapper<Subject>()
                .orderByAsc("sort_order")
                .orderByAsc("id"));
        moveAndReorder(ordered, request.getId(), request.getMove(),
                Subject::getId, Subject::getSortOrder,
                (rowId, sortOrder) -> subjectMapper.update(null, new UpdateWrapper<Subject>()
                        .eq("id", rowId).set("sort_order", sortOrder)));
    }

    /** A-S06 删除学科（逻辑删除；阶段/题目/课程/路线任一存在 → 30007） */
    @Transactional
    public void delete(Long id) {
        requireSubject(id);
        long stageCount = countStagesOfSubject(id);
        long questionCount = subjectStatsMapper.countQuestionsOfSubject(id);
        long courseCount = subjectStatsMapper.countCoursesOfSubject(id);
        long routeCount = subjectStatsMapper.countRoutesOfSubject(id);
        if (stageCount > 0 || questionCount > 0 || courseCount > 0 || routeCount > 0) {
            throw new BizException(CODE_HAS_RELATION, HttpStatus.CONFLICT,
                    subjectDeleteBlockedMessage(stageCount, questionCount, courseCount, routeCount));
        }
        subjectMapper.deleteById(id);
    }

    // —— A-S07 ~ A-S11 阶段写操作 ——

    /** A-S07 新增阶段（同学科内名称唯一含已删除行 30001；sortOrder 自动排该学科末尾） */
    @Transactional
    public void createStage(Long subjectId, StageCreateRequest request) {
        requireSubject(subjectId);
        String name = request.getName().trim();
        requireStageNameAvailable(subjectId, name, null);

        Stage stage = new Stage();
        stage.setSubjectId(subjectId);
        stage.setName(name);
        stage.setIcon(blankToNull(request.getIcon()));
        stage.setSortOrder(stageMapper.selectNextSortOrder(subjectId));
        stage.setStatus(1);
        insertStage(stage);
    }

    /** A-S08 编辑阶段（名称唯一口径同 A-S07，排除自身；PUT 全量替换） */
    @Transactional
    public void updateStage(Long subjectId, Long id, StageUpdateRequest request) {
        requireStage(subjectId, id);
        String name = request.getName().trim();
        requireStageNameAvailable(subjectId, name, id);

        // PUT 全量替换：icon 显式写入（空即清空为 NULL，不走 updateById 的 null 跳过策略）
        try {
            stageMapper.update(null, new UpdateWrapper<Stage>()
                    .eq("id", id)
                    .set("name", name)
                    .set("icon", blankToNull(request.getIcon())));
        } catch (DuplicateKeyException e) {
            throw nameExists("阶段名称已存在");
        }
    }

    /** A-S09 阶段上移/下移（序列限该学科全部未删除阶段，语义同 A-S05） */
    @Transactional
    public void sortStage(Long subjectId, StageSortRequest request) {
        requireStage(subjectId, request.getId());
        List<Stage> ordered = stageMapper.selectList(new QueryWrapper<Stage>()
                .eq("subject_id", subjectId)
                .orderByAsc("sort_order")
                .orderByAsc("id"));
        moveAndReorder(ordered, request.getId(), request.getMove(),
                Stage::getId, Stage::getSortOrder,
                (rowId, sortOrder) -> stageMapper.update(null, new UpdateWrapper<Stage>()
                        .eq("id", rowId).set("sort_order", sortOrder)));
    }

    /** A-S10 阶段启用/停用（status 仅 1/0） */
    @Transactional
    public void updateStageStatus(Long subjectId, Long id, StageStatusRequest request) {
        requireStage(subjectId, id);
        if (!Integer.valueOf(1).equals(request.getStatus())
                && !Integer.valueOf(0).equals(request.getStatus())) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "状态仅支持 1（启用）/ 0（禁用）");
        }
        stageMapper.update(null, new UpdateWrapper<Stage>()
                .eq("id", id).set("status", request.getStatus()));
    }

    /** A-S11 删除阶段（逻辑删除；下有未删除题目 → 30007 并提示题目数） */
    @Transactional
    public void deleteStage(Long subjectId, Long id) {
        requireStage(subjectId, id);
        long questionCount = subjectStatsMapper.countQuestionsOfStage(id);
        if (questionCount > 0) {
            throw new BizException(CODE_HAS_RELATION, HttpStatus.CONFLICT,
                    "该阶段下存在 " + questionCount + " 道题目，无法删除");
        }
        stageMapper.deleteById(id);
    }

    // —— 私有方法 ——

    private Subject requireSubject(Long id) {
        Subject subject = subjectMapper.selectById(id);
        if (subject == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "学科不存在");
        }
        return subject;
    }

    /** 路径参数一致性：学科必须存在，阶段必须存在且属于该学科，否则 10003 */
    private Stage requireStage(Long subjectId, Long stageId) {
        requireSubject(subjectId);
        Stage stage = stageMapper.selectById(stageId);
        if (stage == null || !Objects.equals(stage.getSubjectId(), subjectId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "阶段不存在或不属于该学科");
        }
        return stage;
    }

    /** 名称唯一 = 删除后占位：与任意行（含 delete_flag=1）重复即 30001 */
    private void requireSubjectNameAvailable(String name, Long excludeId) {
        if (subjectMapper.countNameIncludingDeleted(name, excludeId) > 0) {
            throw nameExists("学科名称已存在");
        }
    }

    private void requireStageNameAvailable(Long subjectId, String name, Long excludeId) {
        if (stageMapper.countNameIncludingDeleted(subjectId, name, excludeId) > 0) {
            throw nameExists("阶段名称已存在");
        }
    }

    /** 兜底：并发下唯一索引冲突转 30001 */
    private void insertSubject(Subject subject) {
        try {
            subjectMapper.insert(subject);
        } catch (DuplicateKeyException e) {
            throw nameExists("学科名称已存在");
        }
    }

    private void insertStage(Stage stage) {
        try {
            stageMapper.insert(stage);
        } catch (DuplicateKeyException e) {
            throw nameExists("阶段名称已存在");
        }
    }

    private BizException nameExists(String message) {
        return new BizException(CODE_NAME_EXISTS, HttpStatus.CONFLICT, message);
    }

    private long countStagesOfSubject(Long subjectId) {
        Long count = stageMapper.selectCount(new QueryWrapper<Stage>().eq("subject_id", subjectId));
        return count != null ? count : 0L;
    }

    /**
     * A-S06 删除提示：按需求 4.3.1 三种情况（下有阶段与题目 / 仅有阶段 / 无阶段）组织，
     * 需求文档无逐字文案，贴近原型 prototype/admin/subjects.html 确认弹窗口径自拟；
     * 无阶段但有题目/课程/路线关联时按实际关联内容提示。
     */
    private String subjectDeleteBlockedMessage(long stageCount, long questionCount,
                                               long courseCount, long routeCount) {
        if (stageCount > 0 && questionCount > 0) {
            return "该学科下存在 " + stageCount + " 个阶段和 " + questionCount + " 道题目，无法删除";
        }
        if (stageCount > 0) {
            return "该学科下存在 " + stageCount + " 个阶段，无法删除";
        }
        if (questionCount > 0) {
            return "该学科下存在 " + questionCount + " 道题目，无法删除";
        }
        if (courseCount > 0) {
            return "该学科下存在 " + courseCount + " 门关联课程，无法删除";
        }
        return "该学科下存在 " + routeCount + " 条学习路线，无法删除";
    }

    /**
     * 上移/下移一格并全量重排 sortOrder=1..n：
     * 按 (sortOrder, id) 的当前有序序列与相邻项交换，解决 sortOrder 重复导致移动无效；
     * 序列首项 up、末项 down 为空操作（直接返回成功，无副作用）。
     */
    private <T> void moveAndReorder(List<T> ordered, Long targetId, String move,
                                    Function<T, Long> idGetter,
                                    Function<T, Integer> sortOrderGetter,
                                    java.util.function.BiConsumer<Long, Integer> persistSort) {
        if (!MOVE_UP.equals(move) && !MOVE_DOWN.equals(move)) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "移动方向仅支持 up/down");
        }
        int index = -1;
        for (int i = 0; i < ordered.size(); i++) {
            if (Objects.equals(idGetter.apply(ordered.get(i)), targetId)) {
                index = i;
                break;
            }
        }
        if (index < 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "记录不存在");
        }
        int swapIndex = MOVE_UP.equals(move) ? index - 1 : index + 1;
        if (swapIndex < 0 || swapIndex >= ordered.size()) {
            // 首/末位再移动为空操作
            return;
        }
        T target = ordered.get(index);
        ordered.set(index, ordered.get(swapIndex));
        ordered.set(swapIndex, target);

        for (int i = 0; i < ordered.size(); i++) {
            T row = ordered.get(i);
            if (!Objects.equals(sortOrderGetter.apply(row), i + 1)) {
                persistSort.accept(idGetter.apply(row), i + 1);
            }
        }
    }

    private Map<Long, Long> toCountMap(List<IdCount> rows) {
        return rows.stream()
                .filter(row -> row.getId() != null)
                .collect(Collectors.toMap(IdCount::getId,
                        row -> row.getCnt() != null ? row.getCnt() : 0L,
                        (a, b) -> a));
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}

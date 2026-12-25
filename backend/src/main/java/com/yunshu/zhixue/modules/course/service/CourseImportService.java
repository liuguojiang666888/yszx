package com.yunshu.zhixue.modules.course.service;

import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.exception.FileErrorException;
import com.yunshu.zhixue.common.response.ApiResponse.FileErrorItem;
import com.yunshu.zhixue.modules.course.dto.CourseRequests;
import com.yunshu.zhixue.modules.course.dto.CourseResponses.ImportConfirmResponse;
import com.yunshu.zhixue.modules.course.dto.CourseResponses.ImportPreviewResponse;
import com.yunshu.zhixue.modules.course.dto.CourseResponses.PreviewRow;
import com.yunshu.zhixue.modules.course.entity.Course;
import com.yunshu.zhixue.modules.course.mapper.CourseMapper;
import com.yunshu.zhixue.modules.course.mapper.CourseStatsMapper;
import com.yunshu.zhixue.modules.course.mapper.CourseStatsMapper.RouteRefStat;
import com.yunshu.zhixue.support.operationlog.OperationLogRecorder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 课程库 Excel 两段式批量导入（A-C06 预览 / A-C07 确认 / A-C08 模板，04 §5.4）。
 *
 * <p>口径：任一行无效即整份拒绝（HTTP 400 + 30005 + fileErrors，一行不写库）；
 * 警告行（如学科名不匹配兜底「其他学科」）照常入库；Excel 为权威数据源，
 * 空列按空值写入；匹配键「有 BV 号取 bvid，无则 name+source」，命中即覆盖更新。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourseImportService {

    private static final int CODE_NAME_BVID_CONFLICT = 30001;
    private static final int MAX_DATA_ROWS = 2000;
    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final int PREVIEW_ROW_LIMIT = 200;
    private static final Duration PREVIEW_TTL = Duration.ofMinutes(30);

    private static final String COL_NAME = "课程名称";
    private static final String COL_SUBJECTS = "所属学科";
    private static final String COL_SOURCE = "来源";
    private static final String COL_DURATION = "时长（分钟）";
    private static final String COL_BVID = "BV号";
    private static final String COL_COVER = "封面";
    private static final String COL_LINK = "播放链接";

    private static final String STATUS_CREATE = "create";
    private static final String STATUS_UPDATE = "update";
    private static final String STATUS_WARNING = "warning";

    private final CourseMapper courseMapper;
    private final CourseStatsMapper courseStatsMapper;
    private final CourseService courseService;
    private final StringRedisTemplate redisTemplate;
    private final OperationLogRecorder operationLogRecorder;
    private final ObjectMapper objectMapper;

    // —— A-C06 预览 ——

    /** 两段式①：上传 Excel → 文件级与逐行校验 → 预览（不写库）+ 预览 token */
    public ImportPreviewResponse preview(MultipartFile file, Long adminId) {
        requireValidFile(file);
        List<Map<Integer, String>> allRows = parseExcel(file);
        requireHeader(allRows);
        List<String> headers = toHeaderList(allRows.get(0));
        int columnIndex = headers.size();

        List<String[]> rawRows = readDataRows(allRows, columnIndex);
        if (rawRows.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "文件中没有数据行");
        }
        if (rawRows.size() > MAX_DATA_ROWS) {
            throw new BizException(ErrorCode.VALIDATION_FAILED,
                    "数据行超过 " + MAX_DATA_ROWS + " 行，请拆分文件后重新上传");
        }

        // 逐行校验：任一行无效 → 30005 + 全部行级错误，整份拒绝
        List<FileErrorItem> fileErrors = new ArrayList<>();
        List<ImportCourseRow> rows = new ArrayList<>();
        for (int i = 0; i < rawRows.size(); i++) {
            int excelRow = i + 2; // 表头占第 1 行，数据从物理第 2 行起
            ImportCourseRow row = parseAndValidateRow(headers, rawRows.get(i), excelRow,
                    i + 1, fileErrors);
            if (row != null) {
                rows.add(row);
            }
        }
        if (!fileErrors.isEmpty()) {
            throw new FileErrorException("文件存在 " + fileErrors.size() + " 处错误，已整份拒绝",
                    fileErrors);
        }

        // 同一文件内 BV 号重复：后行覆盖前行、仅保留一条（A-C07）
        rows = dedupeByBvid(rows);

        Map<String, Long> matchedCourseIds = findMatchedCourseIds(rows);
        long routeReferencedCourseCount = 0;
        long routeReferencedRouteCount = 0;
        if (!matchedCourseIds.isEmpty()) {
            RouteRefStat refStat = courseStatsMapper.selectRouteRefStat(
                    List.copyOf(matchedCourseIds.values()));
            if (refStat != null) {
                routeReferencedCourseCount = refStat.getCourseCount() != null
                        ? refStat.getCourseCount() : 0;
                routeReferencedRouteCount = refStat.getRouteCount() != null
                        ? refStat.getRouteCount() : 0;
            }
        }

        String fileName = file.getOriginalFilename() != null
                ? file.getOriginalFilename() : "course_import.xlsx";
        String previewToken = UUID.randomUUID().toString().replace("-", "");
        String key = previewKey(adminId, previewToken);
        redisTemplate.opsForValue().set(key, toPayloadJson(fileName, rows), PREVIEW_TTL);

        int createCount = 0;
        int updateCount = 0;
        int warningCount = 0;
        List<PreviewRow> previewRows = new ArrayList<>();
        for (ImportCourseRow row : rows) {
            boolean matched = matchedCourseIds.containsKey(matchKey(row));
            if (matched) {
                updateCount++;
            } else {
                createCount++;
            }
            boolean warned = !row.getWarnings().isEmpty();
            if (warned) {
                warningCount++;
            }
            if (previewRows.size() < PREVIEW_ROW_LIMIT) {
                previewRows.add(new PreviewRow(row.getExcelRow(),
                        warned ? STATUS_WARNING : (matched ? STATUS_UPDATE : STATUS_CREATE),
                        row.getName(), row.getBvid(), row.getDurationMinutes(),
                        row.getWarnings()));
            }
        }

        return new ImportPreviewResponse(rows.size(), createCount, updateCount, warningCount,
                previewRows, rows.size() > PREVIEW_ROW_LIMIT,
                routeReferencedCourseCount, routeReferencedRouteCount, previewToken);
    }

    // —— A-C07 确认 ——

    /** 两段式②：携带预览 token 单事务批量入库并消费 token（同步，Q10） */
    @Transactional
    public ImportConfirmResponse confirm(String previewToken, Long adminId) {
        String key = previewKey(adminId, previewToken);
        String json = redisTemplate.opsForValue().get(key);
        if (json == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "预览已过期或不存在，请重新上传文件");
        }
        PreviewPayload payload;
        try {
            payload = objectMapper.readValue(json, PreviewPayload.class);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "预览数据已损坏，请重新上传文件");
        }

        int baseSort = courseMapper.selectNextSortOrder();
        int createCount = 0;
        int updateCount = 0;
        for (ImportCourseRow row : payload.getRows()) {
            Long existingId = findExistingCourseId(row);
            if (existingId != null) {
                overwriteCourse(existingId, row, baseSort + row.getDataSeq());
                courseService.syncExtraSubjects(existingId,
                        new LinkedHashSet<>(row.getExtraSubjectIds()));
                updateCount++;
            } else {
                Course course = insertCourseFromRow(row, baseSort + row.getDataSeq());
                courseService.syncExtraSubjects(course.getId(),
                        new LinkedHashSet<>(row.getExtraSubjectIds()));
                createCount++;
            }
        }

        redisTemplate.delete(key);
        operationLogRecorder.record("导入", "课程",
                "文件 " + payload.getFileName() + "：新增 " + createCount + " 门、更新 " + updateCount + " 门");
        return new ImportConfirmResponse(createCount, updateCount,
                createCount + updateCount);
    }

    // —— A-C08 模板 ——

    /** 导入模板：7 列表头 + 1 行示例（EasyExcel head 每个内层 List 为一列） */
    public byte[] buildTemplate() {
        List<List<String>> head = List.of(
                List.of(COL_NAME), List.of(COL_SUBJECTS), List.of(COL_SOURCE),
                List.of(COL_DURATION), List.of(COL_BVID), List.of(COL_COVER), List.of(COL_LINK));
        List<List<String>> data = List.of(List.of(
                "示例课程名称", "AI大模型开发", "B站", "30",
                "BV1Abc1234D5",
                "https://example.com/cover.jpg",
                "https://www.bilibili.com/video/BV1Abc1234D5"));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        EasyExcel.write(out).head(head).sheet("课程导入模板").doWrite(data);
        return out.toByteArray();
    }

    /** 模板响应的 Content-Disposition（§2.10 RFC 5987） */
    public static String templateContentDisposition() {
        String encoded = java.net.URLEncoder.encode("course_import_template.xlsx",
                        StandardCharsets.UTF_8)
                .replace("+", "%20");
        return "attachment; filename=\"course_import_template.xlsx\"; filename*=UTF-8''" + encoded;
    }

    // —— 文件级与解析 ——

    private void requireValidFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.INVALID_FILE, "上传文件为空");
        }
        String fileName = file.getOriginalFilename() != null
                ? file.getOriginalFilename().toLowerCase() : "";
        if (!fileName.endsWith(".xlsx") && !fileName.endsWith(".xls")) {
            throw new BizException(ErrorCode.INVALID_FILE, "仅支持 .xlsx / .xls 文件");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new BizException(ErrorCode.INVALID_FILE, "文件大小不能超过 5MB");
        }
    }

    /** EasyExcel 流式读取首个工作表（headRowNumber=0：首行即表头，按表头名识别列） */
    private List<Map<Integer, String>> parseExcel(MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            List<Map<Integer, String>> rows = EasyExcel.read(inputStream)
                    .headRowNumber(0)
                    .sheet()
                    .doReadSync();
            return rows != null ? rows : List.of();
        } catch (Exception e) {
            log.warn("课程导入 Excel 解析失败：{}", e.getMessage());
            throw new BizException(ErrorCode.INVALID_FILE, "文件内容无法解析，请使用标准 Excel 文件");
        }
    }

    private void requireHeader(List<Map<Integer, String>> allRows) {
        if (allRows.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_FAILED, "文件中没有数据行");
        }
        Map<Integer, String> headerRow = allRows.get(0);
        Set<String> headerNames = new HashSet<>(headerRow.values());
        List<String> missing = new ArrayList<>();
        if (!headerNames.contains(COL_NAME)) {
            missing.add(COL_NAME);
        }
        if (!headerNames.contains(COL_DURATION)) {
            missing.add(COL_DURATION);
        }
        if (!missing.isEmpty()) {
            throw new BizException(ErrorCode.VALIDATION_FAILED,
                    "缺少必需列：" + String.join("、", missing));
        }
    }

    /** 表头 → 列索引（列顺序可变；可选列缺失时索引为 -1） */
    private List<String> toHeaderList(Map<Integer, String> headerRow) {
        int maxIndex = headerRow.keySet().stream().mapToInt(Integer::intValue).max().orElse(-1);
        List<String> headers = new ArrayList<>(maxIndex + 1);
        for (int i = 0; i <= maxIndex; i++) {
            headers.add(null);
        }
        headerRow.forEach((index, name) -> {
            if (name != null && headers.get(index) == null) {
                headers.set(index, name.trim());
            }
        });
        return headers;
    }

    private List<String[]> readDataRows(List<Map<Integer, String>> allRows, int columnIndex) {
        List<String[]> dataRows = new ArrayList<>();
        for (int i = 1; i < allRows.size(); i++) {
            Map<Integer, String> rowMap = allRows.get(i);
            String[] values = new String[columnIndex];
            boolean empty = true;
            for (Map.Entry<Integer, String> cell : rowMap.entrySet()) {
                if (cell.getKey() < columnIndex) {
                    String value = cell.getValue() != null ? cell.getValue().trim() : "";
                    values[cell.getKey()] = value;
                    if (!value.isEmpty()) {
                        empty = false;
                    }
                }
            }
            if (!empty) {
                dataRows.add(values);
            }
        }
        return dataRows;
    }

    // —— 逐行校验 ——

    private ImportCourseRow parseAndValidateRow(List<String> headers, String[] values,
                                                int excelRow, int dataSeq,
                                                List<FileErrorItem> fileErrors) {
        Map<String, String> cells = new HashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            String header = headers.get(i);
            if (header != null) {
                cells.put(header, i < values.length && values[i] != null ? values[i] : "");
            }
        }

        int before = fileErrors.size();

        // 课程名称（必需）
        String name = cells.getOrDefault(COL_NAME, "").trim();
        if (name.isEmpty()) {
            fileErrors.add(new FileErrorItem(excelRow, COL_NAME, "课程名称不能为空"));
        } else if (name.length() > 100) {
            fileErrors.add(new FileErrorItem(excelRow, COL_NAME, "课程名称不能超过 100 个字符"));
        }

        // 时长（必需，非负整数）
        Integer duration = parseDuration(cells.getOrDefault(COL_DURATION, ""), excelRow, fileErrors);

        // BV号（可选；填了须格式合法，且未被已删除课程占位——
        // 被未删除课程占用属正常覆盖更新匹配，不在此拒绝）
        String bvid = blankToNull(cells.get(COL_BVID));
        if (bvid != null) {
            if (!CourseRequests.isValidBvid(bvid)) {
                fileErrors.add(new FileErrorItem(excelRow, COL_BVID, "BV号格式不正确"));
            } else if (courseMapper.countBvidDeleted(bvid) > 0) {
                fileErrors.add(new FileErrorItem(excelRow, COL_BVID, "BV号已被已删除课程占用"));
            }
        }

        // 封面 / 播放链接（可选；填了须 http(s) 且 ≤500）
        String coverUrl = validateLink(cells.get(COL_COVER), COL_COVER, excelRow, fileErrors);
        String link = validateLink(cells.get(COL_LINK), COL_LINK, excelRow, fileErrors);

        // 来源（可选：空/B站 → 1，其他文本 → 2；不产生行级错误）
        int source = parseSource(cells.get(COL_SOURCE));

        // 所属学科（可选；多值逗号分隔，第 1 个匹配者为主学科，其余匹配者进关联表；
        // 名称不匹配 → 警告并兜底忽略/其他学科，行照常入库）
        List<String> warnings = new ArrayList<>();
        Long subjectId = null;
        List<Long> extraSubjectIds = new ArrayList<>();
        String subjectsRaw = cells.get(COL_SUBJECTS);
        if (subjectsRaw != null && !subjectsRaw.isBlank()) {
            Set<Long> seen = new LinkedHashSet<>();
            for (String part : subjectsRaw.split("[,，、;；]")) {
                String subjectName = part.trim();
                if (subjectName.isEmpty()) {
                    continue;
                }
                Long matchedId = courseStatsMapper.selectSubjectIdByName(subjectName);
                if (matchedId == null) {
                    warnings.add("学科「" + subjectName + "」未匹配，已忽略");
                } else if (subjectId == null) {
                    subjectId = matchedId;
                    seen.add(matchedId);
                } else if (seen.add(matchedId)) {
                    extraSubjectIds.add(matchedId);
                }
            }
            if (subjectId == null && warnings.size() > 0) {
                warnings.add("已归入其他学科");
            }
        }

        if (fileErrors.size() > before) {
            return null;
        }
        ImportCourseRow row = new ImportCourseRow();
        row.setExcelRow(excelRow);
        row.setDataSeq(dataSeq);
        row.setName(name);
        row.setSource(source);
        row.setDurationMinutes(duration);
        row.setBvid(bvid);
        row.setCoverUrl(coverUrl);
        row.setLink(link);
        row.setSubjectId(subjectId);
        row.setExtraSubjectIds(extraSubjectIds);
        row.setWarnings(warnings);
        return row;
    }

    private Integer parseDuration(String raw, int excelRow, List<FileErrorItem> fileErrors) {
        String value = raw != null ? raw.trim() : "";
        if (value.isEmpty()) {
            fileErrors.add(new FileErrorItem(excelRow, COL_DURATION, "时长（分钟）不能为空"));
            return null;
        }
        try {
            double parsed = Double.parseDouble(value);
            if (parsed < 0 || parsed != Math.floor(parsed) || parsed > Integer.MAX_VALUE) {
                fileErrors.add(new FileErrorItem(excelRow, COL_DURATION, "时长（分钟）必须为非负整数"));
                return null;
            }
            return (int) parsed;
        } catch (NumberFormatException e) {
            fileErrors.add(new FileErrorItem(excelRow, COL_DURATION, "时长（分钟）必须为整数"));
            return null;
        }
    }

    private String validateLink(String raw, String field, int excelRow,
                                List<FileErrorItem> fileErrors) {
        String value = raw != null ? raw.trim() : "";
        if (value.isEmpty()) {
            return null;
        }
        if (value.length() > 500) {
            fileErrors.add(new FileErrorItem(excelRow, field, field + "不能超过 500 个字符"));
            return null;
        }
        if (!value.startsWith("http://") && !value.startsWith("https://")) {
            fileErrors.add(new FileErrorItem(excelRow, field, field + "必须为 http(s) 链接"));
            return null;
        }
        return value;
    }

    private int parseSource(String raw) {
        String value = raw != null ? raw.trim() : "";
        if (value.isEmpty() || "B站".equals(value)) {
            return 1;
        }
        return 2;
    }

    // —— 匹配与写库 ——

    /** 文件内 BV 号重复合并：后行覆盖前行，保留后行行号与序号 */
    private List<ImportCourseRow> dedupeByBvid(List<ImportCourseRow> rows) {
        Map<String, ImportCourseRow> byBvid = new LinkedHashMap<>();
        List<ImportCourseRow> result = new ArrayList<>();
        for (ImportCourseRow row : rows) {
            if (row.getBvid() != null) {
                ImportCourseRow previous = byBvid.get(row.getBvid());
                if (previous != null) {
                    result.remove(previous);
                }
                byBvid.put(row.getBvid(), row);
            }
            result.add(row);
        }
        return result;
    }

    /** 匹配键：有 BV 号取 bvid，无则 name+source（A-C07） */
    private String matchKey(ImportCourseRow row) {
        return row.getBvid() != null ? "b:" + row.getBvid()
                : "n:" + row.getName() + "|" + row.getSource();
    }

    /** 批量查库中未删除的命中课程（覆盖更新目标） */
    private Map<String, Long> findMatchedCourseIds(List<ImportCourseRow> rows) {
        List<String> bvids = rows.stream().map(ImportCourseRow::getBvid)
                .filter(Objects::nonNull).distinct().toList();
        Map<String, Long> matched = new HashMap<>();
        if (!bvids.isEmpty()) {
            courseMapper.selectList(new QueryWrapper<Course>()
                            .eq("delete_flag", 0).in("bvid", bvids)).forEach(course ->
                    matched.put("b:" + course.getBvid(), course.getId()));
        }
        for (ImportCourseRow row : rows) {
            if (row.getBvid() == null) {
                String key = matchKey(row);
                if (!matched.containsKey(key)) {
                    Course hit = findByNameAndSource(row.getName(), row.getSource());
                    if (hit != null) {
                        matched.put(key, hit.getId());
                    }
                }
            }
        }
        return matched;
    }

    private Long findExistingCourseId(ImportCourseRow row) {
        if (row.getBvid() != null) {
            Course hit = courseMapper.selectOne(new QueryWrapper<Course>()
                    .eq("delete_flag", 0).eq("bvid", row.getBvid()).last("LIMIT 1"));
            return hit != null ? hit.getId() : null;
        }
        Course hit = findByNameAndSource(row.getName(), row.getSource());
        return hit != null ? hit.getId() : null;
    }

    private Course findByNameAndSource(String name, int source) {
        return courseMapper.selectOne(new QueryWrapper<Course>()
                .eq("delete_flag", 0).eq("name", name).eq("source", source)
                .orderByAsc("id").last("LIMIT 1"));
    }

    /** 覆盖更新：Excel 为空的列按空值写入（权威数据源，不保留库中原值） */
    private void overwriteCourse(Long id, ImportCourseRow row, int sortOrder) {
        try {
            courseMapper.update(null, new UpdateWrapper<Course>()
                    .eq("id", id)
                    .set("name", row.getName())
                    .set("cover_url", row.getCoverUrl())
                    .set("duration_minutes", row.getDurationMinutes())
                    .set("source", row.getSource())
                    .set("link", row.getLink())
                    .set("bvid", row.getBvid())
                    .set("subject_id", row.getSubjectId())
                    .set("sort_order", sortOrder));
        } catch (DuplicateKeyException e) {
            throw bvidConflict();
        }
    }

    private Course insertCourseFromRow(ImportCourseRow row, int sortOrder) {
        Course course = new Course();
        course.setName(row.getName());
        course.setCoverUrl(row.getCoverUrl());
        course.setDurationMinutes(row.getDurationMinutes());
        course.setSource(row.getSource());
        course.setLink(row.getLink());
        course.setBvid(row.getBvid());
        course.setSubjectId(row.getSubjectId());
        course.setSortOrder(sortOrder);
        try {
            courseMapper.insert(course);
        } catch (DuplicateKeyException e) {
            throw bvidConflict();
        }
        return course;
    }

    private BizException bvidConflict() {
        return new BizException(CODE_NAME_BVID_CONFLICT, HttpStatus.CONFLICT, "BV号已存在");
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    // —— Redis 预览 token ——

    private String previewKey(Long adminId, String token) {
        return "course:import:preview:" + adminId + ":" + token;
    }

    private String toPayloadJson(String fileName, List<ImportCourseRow> rows) {
        try {
            PreviewPayload payload = new PreviewPayload();
            payload.setFileName(fileName);
            payload.setRows(rows);
            return objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "预览数据生成失败");
        }
    }

    /** 预览 payload（Redis 持久化，confirm 消费） */
    @Data
    public static class PreviewPayload {
        private String fileName;
        private List<ImportCourseRow> rows;
    }

    /** 校验通过的导入行（Redis 持久化；字段即最终写库值） */
    @Data
    public static class ImportCourseRow {
        /** Excel 物理行号（含表头） */
        private int excelRow;
        /** 数据行序号（1 起，sort_order = 批次基数 + dataSeq） */
        private int dataSeq;
        private String name;
        /** 1 B站 / 2 其他 */
        private int source;
        private int durationMinutes;
        private String bvid;
        private String coverUrl;
        private String link;
        /** 主学科；null=其他学科 */
        private Long subjectId;
        private List<Long> extraSubjectIds;
        private List<String> warnings;
    }
}

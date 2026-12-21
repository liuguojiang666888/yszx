package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.util.TimeConverter;
import com.yunshu.zhixue.modules.system.dto.SystemDtos.LogRow;
import com.yunshu.zhixue.security.SecurityUtils;
import com.yunshu.zhixue.support.operationlog.IpHolder;
import com.yunshu.zhixue.support.operationlog.OperationLogRecord;
import com.yunshu.zhixue.support.operationlog.OperationLogRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 操作日志（A-G01 ~ A-G04，04 §5.11）。
 * operationType 筛选用需求 §4.5.3 的 7 组中文标签，按附录 C 展开为 action IN (…)。
 */
@Service
@RequiredArgsConstructor
public class OperationLogService {

    /** 筛选标签 → action 展开（04 附录 C / Y6：标签取值与原型下拉 value 一致） */
    private static final Map<String, List<String>> OPERATION_TYPE_EXPANSION = Map.of(
            "登录", List.of("登录"),
            "新增|创建|上传", List.of("新增", "创建", "上传"),
            "修改|更新|编辑", List.of("修改", "更新", "编辑"),
            "删除", List.of("删除"),
            "禁用|启用", List.of("禁用启用", "启用", "禁用"),
            "其他", List.of("登出", "导出", "其他"));

    private static final DateTimeFormatter FILE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final OperationLogRecordMapper operationLogRecordMapper;

    /** A-G01 列表（keyword 模糊匹配操作人/操作类型/对象描述；日期按北京日界） */
    public IPage<LogRow> list(String keyword, String operationType,
                              LocalDate startDate, LocalDate endDate,
                              long page, long pageSize) {
        QueryWrapper<OperationLogRecord> wrapper = buildQuery(keyword, operationType, startDate, endDate);
        wrapper.orderByDesc("created_at").orderByDesc("id");
        IPage<OperationLogRecord> result = operationLogRecordMapper.selectPage(new Page<>(page, pageSize), wrapper);
        return result.convert(this::toRow);
    }

    /** A-G02 详情 */
    public LogRow detail(Long id) {
        OperationLogRecord record = operationLogRecordMapper.selectById(id);
        if (record == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "日志不存在");
        }
        return toRow(record);
    }

    /** A-G03 导出 CSV（全量，带 BOM；文件名 RFC 5987 编码由 Controller 设置） */
    public ExportResult exportAll() {
        List<OperationLogRecord> records = operationLogRecordMapper.selectList(
                new QueryWrapper<OperationLogRecord>().orderByDesc("created_at").orderByDesc("id"));
        StringBuilder csv = new StringBuilder("\uFEFF"); // UTF-8 BOM，Excel 正确识别中文
        csv.append("日志ID,操作人,操作类型,对象类型,对象描述,IP地址,操作时间\r\n");
        for (OperationLogRecord record : records) {
            csv.append(escapeCsv(record.getId())).append(',')
                    .append(escapeCsv(record.getUsername())).append(',')
                    .append(escapeCsv(record.getAction())).append(',')
                    .append(escapeCsv(record.getTargetType())).append(',')
                    .append(escapeCsv(record.getTargetName())).append(',')
                    .append(escapeCsv(record.getIp())).append(',')
                    .append(escapeCsv(formatTime(TimeConverter.toDisplay(record.getCreatedAt()))))
                    .append("\r\n");
        }
        String fileName = "操作日志_" + LocalDateTime.now().format(FILE_TIME_FORMAT) + ".csv";
        return new ExportResult(csv.toString().getBytes(StandardCharsets.UTF_8), fileName);
    }

    /** A-G04 清空日志：物理删除全部 + 同事务写入一条留痕（X7，清空后恰余 1 条） */
    @Transactional
    public void clear() {
        operationLogRecordMapper.deleteAll();
        OperationLogRecord trail = new OperationLogRecord();
        trail.setUserId(SecurityUtils.requireUser().getId());
        trail.setUsername(SecurityUtils.requireUser().getAccount());
        trail.setAction("删除");
        trail.setTargetType("操作日志");
        trail.setTargetName("全部日志");
        trail.setIp(IpHolder.get());
        trail.setCreatedAt(TimeConverter.nowUtc());
        operationLogRecordMapper.insert(trail);
    }

    // —— 私有方法 ——

    private QueryWrapper<OperationLogRecord> buildQuery(String keyword, String operationType,
                                                        LocalDate startDate, LocalDate endDate) {
        QueryWrapper<OperationLogRecord> wrapper = new QueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String like = keyword.trim();
            wrapper.and(w -> w.like("username", like).or().like("action", like).or().like("target_name", like));
        }
        List<String> actions = expandOperationType(operationType);
        if (actions != null) {
            wrapper.in("action", actions);
        }
        if (startDate != null) {
            wrapper.ge("created_at", TimeConverter.displayDayStartToUtc(startDate.atStartOfDay()));
        }
        if (endDate != null) {
            // 北京日界闭区间：上界取次日 0 点（转 UTC）
            wrapper.lt("created_at", TimeConverter.displayDayStartToUtc(endDate.plusDays(1).atStartOfDay()));
        }
        return wrapper;
    }

    /** 标签展开；不传/全部/未知标签 → 不过滤 */
    private List<String> expandOperationType(String operationType) {
        if (operationType == null || operationType.isBlank() || "全部".equals(operationType)) {
            return null;
        }
        return OPERATION_TYPE_EXPANSION.get(operationType);
    }

    private LogRow toRow(OperationLogRecord record) {
        return new LogRow(record.getId(), record.getUsername(), record.getAction(),
                record.getTargetType(), record.getTargetName(), record.getIp(),
                TimeConverter.toDisplay(record.getCreatedAt()));
    }

    private String formatTime(LocalDateTime display) {
        return display != null ? display.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : "";
    }

    /** CSV 字段转义（逗号/引号/换行加引号，04 §5.11 A-G03） */
    private String escapeCsv(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    /** A-G03 导出产物（字节 + 文件名） */
    public record ExportResult(byte[] content, String fileName) {
    }
}

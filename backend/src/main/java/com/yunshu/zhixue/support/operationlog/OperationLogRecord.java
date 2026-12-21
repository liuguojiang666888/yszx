package com.yunshu.zhixue.support.operationlog;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志（03 §4.5；例外表：无 delete_flag，「清空日志」=物理删除）。
 * created_at 由应用写入 UTC 值（列无默认值）。
 */
@Data
@TableName("operation_log")
public class OperationLogRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 执行人 → admin_user.id（弱关联，仅追溯） */
    private Long userId;

    /** 执行人用户名快照 */
    private String username;

    /** 操作类型（中文枚举）：登录/登出/新增/修改/删除/禁用启用/导出/其他 */
    private String action;

    /** 操作对象类型（中文枚举，直传前端） */
    private String targetType;

    /** 操作对象描述 */
    private String targetName;

    private String ip;

    /** 操作时间（UTC 存储） */
    private LocalDateTime createdAt;
}

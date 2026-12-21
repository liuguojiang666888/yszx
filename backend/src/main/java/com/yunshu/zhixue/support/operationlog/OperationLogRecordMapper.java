package com.yunshu.zhixue.support.operationlog;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OperationLogRecordMapper extends BaseMapper<OperationLogRecord> {

    /** A-G04 清空日志 = 物理删除（operation_log 例外表，03 §6） */
    @Delete("DELETE FROM operation_log")
    int deleteAll();
}

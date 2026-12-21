package com.yunshu.zhixue.common.response;

import lombok.Getter;
import lombok.ToString;

import java.util.List;

/**
 * 统一分页结果（04 §2.4）：page 从 1 起、默认 pageSize 10、最大 100。
 */
@Getter
@ToString
public class PageResult<T> {

    private final List<T> list;
    private final long total;
    private final int page;
    private final int pageSize;

    public PageResult(List<T> list, long total, int page, int pageSize) {
        this.list = list;
        this.total = total;
        this.page = page;
        this.pageSize = pageSize;
    }

    public static <T> PageResult<T> of(List<T> list, long total, int page, int pageSize) {
        return new PageResult<>(list, total, page, pageSize);
    }

    /** 由 MyBatis-Plus 分页结果组装 */
    public static <T> PageResult<T> of(com.baomidou.mybatisplus.core.metadata.IPage<T> page) {
        return new PageResult<>(page.getRecords(), page.getTotal(),
                (int) page.getCurrent(), (int) page.getSize());
    }
}

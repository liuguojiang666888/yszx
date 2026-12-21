package com.yunshu.zhixue.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置（02 D6）。
 *
 * <p>逻辑删除、主键策略、驼峰映射在 application.yml 全局配置；
 * 本类仅注册分页插件（04 §2.4：page 从 1 起、pageSize 最大 100）。
 * 不注册乐观锁插件——阶段 5 评审 A2 已确认不引入 version 列（04 §2.13）。</p>
 */
@Configuration
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        PaginationInnerInterceptor pagination = new PaginationInnerInterceptor(DbType.MYSQL);
        pagination.setMaxLimit(100L);   // 04 §2.4：pageSize 上限 100
        interceptor.addInnerInterceptor(pagination);
        return interceptor;
    }
}

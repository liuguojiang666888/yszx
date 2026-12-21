/**
 * support 横切支撑模块（02 §4.3）。
 *
 * <p>职责：操作日志切面（AOP 拦截管理端写操作 + 登录登出 + 数据导出，异步落库）、
 * 数据权限、字典缓存等跨业务支撑。可依赖 common / security 与各模块的公开能力，
 * 不承载业务规则（业务规则归各领域模块）。</p>
 */
package com.yunshu.zhixue.support;

package com.yunshu.zhixue.security;

/**
 * 登录用户装载器：按令牌 sub 从数据源装载「账号状态 + 角色 + 叶子权限码」（04 §2.8 X9）。
 *
 * <p>骨架阶段由 {@link ClaimLoginUserLoader} 提供仅含令牌声明的实现；
 * auth / system 模块落地后替换为库内装载（账号被删/禁用 → 返回 null，按 10001 处理）。</p>
 */
public interface LoginUserLoader {

    /**
     * @return 装载成功返回 LoginUser；账号不存在/已禁用/已删除返回 null（按 10001 处理）
     */
    LoginUser load(Long userId, String account, String audience);
}

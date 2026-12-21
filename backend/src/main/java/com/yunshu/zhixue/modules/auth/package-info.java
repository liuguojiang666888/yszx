/**
 * auth 认证与登录态模块（02 §4.3）。
 *
 * <p>职责：注册、登录、找回密码、令牌刷新与登出（两端各自入口）；
 * 双端独立 token 签发/刷新/黑名单（02 D7、04 §2.2）。</p>
 *
 * <p>包内分层：controller（portal / admin 二级）、service、mapper、entity、dto、convert。
 * 依赖规则（02 §3.2）：仅依赖 security 与 common 底座；被 system 模块依赖（账号装载）。</p>
 */
package com.yunshu.zhixue.modules.auth;

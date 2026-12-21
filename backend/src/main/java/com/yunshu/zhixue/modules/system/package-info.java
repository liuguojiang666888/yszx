/**
 * system 系统管理模块（02 §4.3）。
 *
 * <p>职责：后台用户、角色、权限树（9 组 33 项）、操作日志、系统设置（仅基本信息，C5）。</p>
 *
 * <p>包内分层：controller / service / mapper / entity / dto / convert。
 * 依赖规则（02 §3.2）：仅管理端接口；提供「按角色装载叶子权限码」给 security（X9）。</p>
 */
package com.yunshu.zhixue.modules.system;

/**
 * student 学员模块（02 §4.3）。
 *
 * <p>职责：学员账号与资料——前台个人中心（P-M01~P-M05）+ 后台学员管理（A-U01~A-U08）。</p>
 *
 * <p>包内分层：controller（portal / admin 二级）、service、mapper、entity、dto、convert。
 * 依赖规则（02 §3.2）：不跨模块直连他表；stats 只读本模块数据。</p>
 */
package com.yunshu.zhixue.modules.student;

/**
 * interview AI 面试模块（02 §4.3）。
 *
 * <p>职责：面试配置与每日 5 次配额校验（Redis TTL，D17 上海日界）、对话式会话、
 * 逐题评分（SSE 流式，D19）、报告生成落库、面试记录（P-I01~P-I08）。
 * 发起阶段不落库（D4-4），逐题得分暂存 Redis，finish 单事务落库。</p>
 *
 * <p>依赖规则（02 §3.2）：依赖 interviewbank、ai；被 stats 只读依赖。</p>
 */
package com.yunshu.zhixue.modules.interview;

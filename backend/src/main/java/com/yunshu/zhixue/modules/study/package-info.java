/**
 * study 刷题与错题模块（02 §4.3）。
 *
 * <p>职责：顺序/随机练习、客观题本地判分、简答经 ai 批改（≥6 分通过，B2）、
 * 错题归集与分级（1/2/≥3 次）、掌握判定（连续答对 3 次）、学习统计更新（P-P01~P-P02、P-W01~P-W05）。</p>
 *
 * <p>依赖规则（02 §3.2）：依赖 question、route（读取）与 ai（gradeAnswer）；被 stats 只读依赖。</p>
 */
package com.yunshu.zhixue.modules.study;

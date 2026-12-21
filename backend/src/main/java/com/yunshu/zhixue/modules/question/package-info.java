/**
 * question 题库模块（02 §4.3）。
 *
 * <p>职责：题目/选项/标签/审核/上下架/Excel 导入导出（A-Q01~A-Q15）；
 * 学员端仅返回已上架题目（P-B01~P-B04）。</p>
 *
 * <p>依赖规则（02 §3.2）：依赖 subject（只读）；被 study（读取与判分配置）、interview 依赖。
 * 不跨模块直连 study 的表。</p>
 */
package com.yunshu.zhixue.modules.question;

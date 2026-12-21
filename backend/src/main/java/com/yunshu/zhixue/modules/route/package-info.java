/**
 * route 学习路线模块（02 §4.3）。
 *
 * <p>职责：学习路线与课程完成勾选——管理端 A-R01~A-R11、学员端 P-R01~P-R03（按学科分组返回，
 * 04 D4-24）；进度 = completedCourseCount / courseCount 四舍五入取整。</p>
 *
 * <p>依赖规则（02 §3.2）：依赖 course、subject（均只读取数经对方 Service）。</p>
 */
package com.yunshu.zhixue.modules.route;

/**
 * 文件：WaveStatus.java
 * 模块：common/enums（公共枚举）
 * 作用：定义配送波次的状态，描述一批配送任务从生成到完成/作废的流转。
 * 主要内容：
 *   - PENDING：待处理；
 *   - READY：待发车；
 *   - DEPARTED：已发车；
 *   - COMPLETED：已完成；
 *   - VOID：已作废。
 * 约定：用于波次调度与发车管理。
 * 被谁使用：DataSeeder（初始化种子数据）。
 */
package com.dineflow.common.enums;

/**
 * 波次状态枚举。
 */
public enum WaveStatus {
    PENDING,   // 待处理
    READY,     // 待发车
    DEPARTED,  // 已发车
    COMPLETED, // 已完成
    VOID       // 已作废
}

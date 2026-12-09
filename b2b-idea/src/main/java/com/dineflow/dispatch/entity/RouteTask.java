/**
 * 文件：RouteTask.java
 * 模块：dispatch（调度管理）
 * 作用：定义路线计算任务实体，对应数据库表 route_task。用于跟踪某个波次的路径规划任务
 *       的执行状态、进度、失败原因与重试次数，支持异步/可重试的路线计算。
 * 主要内容：
 *   - RouteTask：路线计算任务实体，含任务状态、进度、错误信息、重试次数、创建时间。
 * 约定：progress 为 0~100 的进度百分比；errorMessage 仅在失败时写入。
 * 被谁使用：RouteTaskMapper（暂无业务服务直接调用）。
 */
package com.dineflow.dispatch.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("route_task")
public class RouteTask {

    /**
     * 主键，自增，对应列 id。
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 关联波次 id，外键指向 delivery_wave.id，对应列 wave_id。
     */
    private Long waveId;

    /**
     * 任务执行状态（如排队中、执行中、成功、失败），对应列 status。
     */
    private String status;

    /**
     * 执行进度，0~100 的百分比，对应列 progress。
     */
    private Integer progress;

    /**
     * 失败原因，成功时为空，对应列 error_message。
     */
    private String errorMessage;

    /**
     * 重试次数，对应列 retry_count。
     */
    private Integer retryCount;

    /**
     * 创建时间，对应列 created_at。
     */
    private LocalDateTime createdAt;
}

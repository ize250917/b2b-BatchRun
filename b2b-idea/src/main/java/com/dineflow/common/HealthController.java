/**
 * 文件：HealthController.java
 * 模块：common（公共基础组件）
 * 作用：提供应用健康检查端点，供负载均衡、监控或部署脚本探测服务是否存活。
 * 主要内容：
 *   - health：GET /api/health，返回 "ok" 表示服务正常运行。
 * 约定：该接口无需认证，仅用于存活探针。
 * 被谁使用：外部监控/探活系统直接调用。
 */
package com.dineflow.common;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 健康检查控制器，路径前缀为 {@code /api}。
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    /**
     * 健康检查端点。
     *
     * @return 成功响应，data 为 "ok"，表示服务存活
     */
    @GetMapping("/health")
    public ApiResponse<String> health() {
        return ApiResponse.ok("ok");
    }
}

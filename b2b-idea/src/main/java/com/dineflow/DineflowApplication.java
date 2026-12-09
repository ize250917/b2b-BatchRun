/**
 * 文件：DineflowApplication.java
 * 模块：应用启动入口
 * 作用：DineFlow 餐饮 B2B 后端服务的 Spring Boot 启动类，负责引导整个应用的初始化。
 * 主要内容：
 *   - main：通过 SpringApplication.run 启动应用并扫描、装配全部 Bean。
 * 依赖：Spring Boot 自动配置。
 * 被谁使用：由 Spring Boot 容器在启动时加载，是进程的唯一入口。
 */
package com.dineflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * DineFlow 应用主类，使用 {@code @SpringBootApplication} 开启自动配置与组件扫描。
 */
@SpringBootApplication
public class DineflowApplication {

    /**
     * 应用启动入口。
     *
     * @param args 命令行启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(DineflowApplication.class, args);
    }
}

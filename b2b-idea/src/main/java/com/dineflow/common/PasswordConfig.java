/**
 * 文件：PasswordConfig.java
 * 模块：common（公共基础组件）
 * 作用：提供密码加密组件的全局配置，注册 BCrypt 密码编码器，供认证、员工与客户
 *       账号创建/校验时对密码进行哈希，避免明文存储。
 * 主要内容：
 *   - passwordEncoder：注册 BCryptPasswordEncoder 作为 PasswordEncoder 实现。
 * 依赖：Spring Security 的 PasswordEncoder 接口与 BCryptPasswordEncoder 实现。
 * 被谁使用：由 Spring 容器加载；AuthService、CustomerService、EmployeeService
 *           等通过注入 PasswordEncoder 使用。
 */
package com.dineflow.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码编码器配置类，统一注册 BCrypt 实现。
 */
@Configuration
public class PasswordConfig {

    /**
     * 注册 BCrypt 密码编码器。
     *
     * @return BCryptPasswordEncoder 实例，用于密码哈希与校验
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}

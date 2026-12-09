/**
 * 文件：MybatisPlusConfig.java
 * 模块：common（公共基础组件）
 * 作用：MyBatis-Plus 的全局配置，注册分页插件并扫描各模块的 Mapper 接口，
 *       使 Service 中的分页查询能自动拼接 LIMIT 子句。
 * 主要内容：
 *   - mybatisPlusInterceptor：注册分页拦截器，指定数据库类型为 MySQL；
 *   - @MapperScan：扫描 com.dineflow.*.mapper 包下的 Mapper 接口。
 * 依赖：MyBatis-Plus 分页插件。
 * 被谁使用：由 Spring 容器加载；分页插件对全部分页查询生效。
 */
package com.dineflow.common;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置类，注册分页插件并扫描 Mapper 接口。
 */
@Configuration
@MapperScan("com.dineflow.*.mapper")
public class MybatisPlusConfig {

    /**
     * 注册 MyBatis-Plus 拦截器，内置 MySQL 分页拦截器，
     * 为所有基于分页的查询自动追加分页 SQL。
     *
     * @return 配置好分页拦截器的 MybatisPlusInterceptor 实例
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }
}

/**
 * 文件：PageResult.java
 * 模块：common（公共基础组件）
 * 作用：定义统一的分页查询响应结构，固定包含 page、size、total、records 四部分，
 *       供各模块分页接口作为返回数据类型，保证返回结构一致。
 * 主要内容：
 *   - PageResult：分页结果 record，泛型 T 表示单条记录类型；
 *   - 紧凑构造器：records 为空时转为空列表，非空时复制为不可变列表。
 * 约定：records 在构造后不可变，防止调用方意外修改。
 * 被谁使用：product / customer / system 模块各分页 Service 与 Controller。
 */
package com.dineflow.common;

import java.util.List;

/**
 * 统一分页响应体，结构为 {@code { page, size, total, records }}。
 *
 * @param page    当前页码
 * @param size    每页条数
 * @param total   符合条件的总记录数
 * @param records 当前页记录列表
 * @param <T>     记录类型
 */
public record PageResult<T>(int page, int size, long total, List<T> records) {

    /**
     * 紧凑构造器：将 records 规整为不可变列表，空值归一为空列表。
     */
    public PageResult {
        records = records == null ? List.of() : List.copyOf(records);
    }
}

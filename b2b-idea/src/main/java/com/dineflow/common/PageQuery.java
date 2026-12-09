/**
 * 文件：PageQuery.java
 * 模块：common（公共基础组件）
 * 作用：定义统一的分页查询请求基类，约束 page / size 的取值边界，供各模块的
 *       查询 DTO 继承复用，避免每个查询接口重复编写分页参数处理逻辑。
 * 主要内容：
 *   - page：页码，从 1 开始；
 *   - size：每页条数，默认 10，上限 100；
 *   - normalize：就地修正越界值，返回自身以便链式调用。
 * 约定：page 从 1 开始计数（非 0）；size 最小为 1、最大为 100。
 * 被谁使用：product / customer / system 模块的各查询 DTO（如 ProductQuery、
 *           CustomerQuery、EmployeeQuery、StockLogQuery）继承此类。
 */
package com.dineflow.common;

/**
 * 分页查询请求基类。
 * page 从 1 开始；size 默认 10，最大 100。
 */
public class PageQuery {

    /** 每页条数默认值。 */
    private static final int DEFAULT_SIZE = 10;
    /** 每页条数上限。 */
    private static final int MAX_SIZE = 100;

    /** 页码，从 1 开始。 */
    private Integer page;
    /** 每页条数，取值 [1, 100]。 */
    private Integer size;

    /**
     * 就地修正分页参数的越界值，使 Service 可以依赖合理的边界。
     * page 为空或小于 1 时重置为 1；size 为空时取默认值 10，
     * 小于 1 时取 1，大于上限时取上限。
     *
     * @return 当前实例（用于链式调用）
     */
    public PageQuery normalize() {
        if (page == null || page < 1) {
            page = 1;
        }
        if (size == null) {
            size = DEFAULT_SIZE;
        } else if (size < 1) {
            size = 1;
        } else if (size > MAX_SIZE) {
            size = MAX_SIZE;
        }
        return this;
    }

    /**
     * 获取页码。
     *
     * @return 页码
     */
    public Integer getPage() {
        return page;
    }

    /**
     * 设置页码。
     *
     * @param page 页码
     */
    public void setPage(Integer page) {
        this.page = page;
    }

    /**
     * 获取每页条数。
     *
     * @return 每页条数
     */
    public Integer getSize() {
        return size;
    }

    /**
     * 设置每页条数。
     *
     * @param size 每页条数
     */
    public void setSize(Integer size) {
        this.size = size;
    }
}

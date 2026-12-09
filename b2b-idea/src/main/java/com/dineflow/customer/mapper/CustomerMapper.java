/**
 * 文件：CustomerMapper.java
 * 模块：customer（客户/地址/专属价）
 * 作用：客户表 customer 的 MyBatis-Plus 数据访问接口，继承 BaseMapper 自动获得基础 CRUD 能力。
 * 被谁使用：CustomerService、CustomerAddressService、CustomerPriceService、DataSeeder。
 */
package com.dineflow.customer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.customer.entity.Customer;

/**
 * 客户实体的 Mapper，对应数据库表 customer。
 * 继承 BaseMapper<Customer> 提供 selectById / selectList / selectPage / insert / updateById / deleteById 等通用方法。
 */
public interface CustomerMapper extends BaseMapper<Customer> {
}

/**
 * 文件：CustomerAddressMapper.java
 * 模块：customer（客户/地址/专属价）
 * 作用：客户地址表 customer_address 的 MyBatis-Plus 数据访问接口，继承 BaseMapper
 *       自动获得基础 CRUD 能力，无需自定义方法。
 * 被谁使用：CustomerAddressService。
 */
package com.dineflow.customer.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.customer.entity.CustomerAddress;

/**
 * 客户地址实体的 Mapper，对应数据库表 customer_address。
 * 继承 BaseMapper<CustomerAddress> 提供 selectById / selectList / insert / updateById / deleteById 等通用方法。
 */
public interface CustomerAddressMapper extends BaseMapper<CustomerAddress> {
}

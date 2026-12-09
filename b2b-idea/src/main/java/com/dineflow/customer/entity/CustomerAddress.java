/**
 * 文件：CustomerAddress.java
 * 模块：customer（客户/地址/专属价）
 * 作用：定义客户收货地址实体，对应数据库表 customer_address。
 *       地址归属某个客户，含联系人、区域、经纬度，并支持标记默认地址。
 * 主要内容：
 *   - CustomerAddress：客户地址实体，含地址名、详细地址、联系人、区域、经纬度、是否默认。
 * 约定：isDefault 表示默认地址（每个客户至多一个）；longitude/latitude 为 DECIMAL(10,6)。
 * 被谁使用：CustomerAddressService、CustomerAddressMapper、DataSeeder。
 */
package com.dineflow.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 客户收货地址实体，对应表 customer_address。
 * 一个客户可拥有多个地址，其中至多一个默认地址（is_default=1），
 * 下单时会把地址快照写入订单。
 */
@Data
@TableName("customer_address")
public class CustomerAddress {

    /**
     * 主键，自增，对应列 id。
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属客户 id，对应列 customer_id。
     */
    private Long customerId;

    /**
     * 地址名，如“默认地址”，对应列 name。
     */
    private String name;

    /**
     * 详细地址，对应列 detail_address。
     */
    private String detailAddress;

    /**
     * 联系人，对应列 contact_name。
     */
    private String contactName;

    /**
     * 联系电话，对应列 phone。
     */
    private String phone;

    /**
     * 所属区域 id，对应列 region_id。
     */
    private Long regionId;

    /**
     * 经度，对应列 longitude。
     */
    private BigDecimal longitude;

    /**
     * 纬度，对应列 latitude。
     */
    private BigDecimal latitude;

    /**
     * 是否默认地址（true/false），对应列 is_default。
     */
    private Boolean isDefault;

    /**
     * 创建时间，对应列 created_at。
     */
    private LocalDateTime createdAt;
}

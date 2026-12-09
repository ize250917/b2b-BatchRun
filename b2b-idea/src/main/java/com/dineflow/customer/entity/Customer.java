/**
 * 文件：Customer.java
 * 模块：customer（客户管理）
 * 作用：客户（门店）实体，对应数据库表 customer，保存客户的基本档案、登录账号与营业信息。
 *       客户既是下单主体，也拥有登录账号（用户名=手机号，初始密码=手机号后 6 位）。
 * 主要内容：
 *   - 联系信息：name、contactName、phone；
 *   - 登录账号：password、status、mustChangePassword；
 *   - 营业信息：regionId、businessOpenTime、businessCloseTime；
 *   - 其他标记：hasArrears、remark、createdAt。
 * 依赖：MyBatis-Plus 注解 @TableName、@TableId。
 * 被谁使用：CustomerMapper、CustomerService、AuthService、RegionService、DataSeeder。
 */
package com.dineflow.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 客户实体，映射数据库表 customer。
 * 约定：status 存储 UserStatus 枚举名（ENABLED/DISABLED）。
 */
@Data
@TableName("customer")
public class Customer {

    /** 主键，数据库自增（IdType.AUTO），对应列 id。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 客户（门店）名称，对应列 name，非空。 */
    private String name;

    /** 联系人姓名，对应列 contact_name。 */
    private String contactName;

    /** 手机号，同时作为登录用户名，唯一约束 uk_customer_phone，对应列 phone，非空。 */
    private String phone;

    /** 登录密码（BCrypt 加密后的哈希），对应列 password，非空。 */
    private String password;

    /** 所属区域 id，关联区域表 region，对应列 region_id，非空。 */
    private Long regionId;

    /** 营业开始时间（字符串，如 "08:00"），对应列 business_open_time。 */
    private String businessOpenTime;

    /** 营业结束时间（字符串，如 "22:00"），对应列 business_close_time。 */
    private String businessCloseTime;

    /** 账号状态，存储 UserStatus 枚举名，默认 ENABLED，对应列 status。 */
    private String status;

    /** 是否存在欠款标记，对应列 has_arrears（TINYINT，0/1）。 */
    private Boolean hasArrears;

    /** 备注，对应列 remark。 */
    private String remark;

    /** 是否必须在下次登录时修改密码，对应列 must_change_password（TINYINT，0/1）。 */
    private Boolean mustChangePassword;

    /** 创建时间，对应列 created_at。 */
    private LocalDateTime createdAt;
}

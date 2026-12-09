package com.dineflow.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("employee")
public class Employee {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;
    private String username;
    private String password;
    private String phone;
    private String role;
    private String status;
    private Boolean mustChangePassword;
    private LocalDateTime createdAt;
}

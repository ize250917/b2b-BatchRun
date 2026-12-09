package com.dineflow.delivery.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("loading_item")
public class LoadingItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long waveId;
    private Long orderId;
    private Long productId;
    private Integer itemNo;
    private Integer boxCount;
    private BigDecimal weightKg;
    private BigDecimal volumeM3;
    private Boolean checked;
    private Long operatorId;
    private LocalDateTime checkedAt;
}

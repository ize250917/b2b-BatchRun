package com.dineflow.delivery.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("delivery_proof")
public class DeliveryProof {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;
    private Long waveId;
    private String receiverName;
    private LocalDateTime receivedAt;
    private String photoUrl;
    private String remark;
    private String abnormalType;
    private Long submitterId;
}

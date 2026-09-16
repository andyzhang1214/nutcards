package com.nutcards.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "consume_record")
@Data
@NoArgsConstructor
public class ConsumeRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private String userName;
    private Long storeId;    // 所属门店
    private String service;
    private String type;     // RECHARGE（充值）/ CONSUME（核销）
    private int usedTimes;   // 本次核销次数（充值时为 0）
    private int remainTimes; // 操作后剩余次数
    private int amount;      // 充值金额（分）；核销为 0
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}

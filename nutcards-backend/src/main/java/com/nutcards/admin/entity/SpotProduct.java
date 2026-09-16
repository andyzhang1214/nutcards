package com.nutcards.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/** 现场消费物品：管理端维护，小程序现场消费弹层展示，选中自动带出金额 */
@Entity
@Table(name = "spot_product")
@Data
@NoArgsConstructor
public class SpotProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;   // 物品名称
    private int price;     // 价格（分）
    private String status; // ACTIVE / DISABLED
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (status == null) status = "ACTIVE";
    }
}
package com.nutcards.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 次卡套餐（产品定义）：后台配置次数、价格、优惠、可叠加优惠券、有效期。
 * 名称按「{times}次卡」自动生成，用户在充值面板选择购买。
 */
@Entity
@Table(name = "card_product")
@Data
@NoArgsConstructor
public class CardProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private int times;        // 次数
    private int price;        // 价格（分）
    private int discount;     // 优惠金额（分），0 = 无优惠（充值面板展示）
    private boolean stackable; // 有默认优惠时是否允许叠加优惠券（true=允许，false=不允许，默认 false）
    private int validDays;    // 兑换/购买后有效期天数，0 = 永久（不限制）
    private String status;    // ACTIVE / DISABLED
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getName() {
        return times + "次卡";
    }

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (status == null) status = "ACTIVE";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

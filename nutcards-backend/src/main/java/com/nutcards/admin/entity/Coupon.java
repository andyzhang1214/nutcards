package com.nutcards.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "coupon")
@Data
@NoArgsConstructor
public class Coupon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String code;       // 券码（唯一）
    private Long userId;       // 领取人；NULL 表示尚未领取的通用券
    private Long storeId;      // 适用门店
    private String name;       // 券名称
    private String type;       // FULL_REDUCTION 满减 / DISCOUNT 折扣 / CASH 立减 / CARD 赠送次卡
    private int threshold;     // 满减门槛（分），0 表示无门槛
    private int discountValue; // 满减金额（分）或折扣（DISCOUNT 时表示 *100，如 90=9折）
    private int grantTimes;    // 赠送次卡次数：type=CARD 或 grantTimes>0 时，兑换后直接发卡
    private String scope;      // 使用范围：ALL 无限制 / RECHARGE 仅限次卡充值 / SPOT 仅限普通消费
    private String status;     // UNCLAIMED 未领取 / AVAILABLE 可用 / USED 已用 / EXPIRED 过期
    private LocalDate expireAt;
    private LocalDateTime createdAt;

    /** 以下为后台查询展示用（不落库）：领取人昵称/手机号 */
    @Transient
    private String claimUserName;
    @Transient
    private String claimPhone;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (status == null) status = "UNCLAIMED";
        if (scope == null || scope.isBlank()) scope = "ALL";
    }
}

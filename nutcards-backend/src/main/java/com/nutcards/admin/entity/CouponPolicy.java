package com.nutcards.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 优惠券发放策略（后台配置）：
 * - register_coupon：新注册用户自动送券（enabled 后由登录注册流程触发）
 * - broadcast_coupon：一键给全部会员发券（enabled 后由后台手动触发）
 */
@Entity
@Table(name = "coupon_policy")
@Data
@NoArgsConstructor
public class CouponPolicy {

    @Id
    @Column(length = 64)
    private String policyKey;

    private boolean enabled;      // 是否启用

    private String couponType;    // DISCOUNT 折扣券 / CASH 立减券

    private int couponValue;      // DISCOUNT: 90=9折；CASH/FULL_REDUCTION: 金额（分）

    private int threshold;        // 满减门槛（分），0=无门槛（满减券用）

    private int validDays;        // 有效期（天），0=永久

    private String scope;         // 使用条件：ALL 无限制 / RECHARGE 仅次卡 / SPOT 仅现场消费

    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    public void touch() {
        if (updatedAt == null) updatedAt = LocalDateTime.now();
    }
}

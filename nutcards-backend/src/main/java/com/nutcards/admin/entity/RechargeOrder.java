package com.nutcards.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "recharge_order")
@Data
@NoArgsConstructor
public class RechargeOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String orderNo;       // 订单号
    private Long userId;
    private String userName;
    private Long storeId;
    private String cardName;      // 卡名
    private int times;            // 售出次数
    private int amount;           // 原价金额（分）
    private Long couponId;        // 使用的优惠券 id（可选）
    private String couponName;    // 优惠券名称（可选）
    private int discountAmount;   // 优惠金额（分）
    private int payAmount;        // 实付金额（分），可能为 0（券全额抵扣免单）
    private String payStatus;     // UNPAID / PAID / REFUND
    private String transactionId; // 微信支付流水号
    private LocalDateTime paidAt; // 支付完成时间
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (payStatus == null) payStatus = "UNPAID";
    }
}

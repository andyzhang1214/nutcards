package com.nutcards.admin.dto;

import lombok.Data;

/** 统一下单请求（小程序发起充值） */
@Data
public class UnifiedOrderReq {
    private Long cardProductId; // 次卡套餐 id（可选，来自 /api/card-products）
    private int times;        // 充值次数
    private int amount;       // 原价金额（分）
    private String cardName;  // 卡名，可选
    private String service;   // 服务类型，可选
    private Long storeId;     // 门店，可选
    private String couponCode; // 优惠券券码（可选，支付时直接抵扣）
}

package com.nutcards.admin.dto;

import lombok.Data;

/** 次卡套餐新建/编辑请求：次数、价格、优惠、可叠加优惠券、有效期、状态 */
@Data
public class CardProductReq {
    private int times;        // 次数
    private int price;        // 价格（分）
    private Integer discount; // 优惠金额（分），0/空 = 无优惠
    private Boolean stackable; // 有优惠时是否允许叠加优惠券（默认 false）
    private Integer validDays;   // 有效期（天），0/空 = 永久
    private String status;    // ACTIVE / DISABLED，编辑时可选
}

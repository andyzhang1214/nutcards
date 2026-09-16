package com.nutcards.admin.dto;

import lombok.Data;

/** 管理员发放优惠券请求 */
@Data
public class GrantCouponReq {
    private String name;       // 券名称
    private String type;       // FULL_REDUCTION 满减 / DISCOUNT 折扣
    private Integer threshold;     // 满减门槛（分），0=无门槛
    private Integer discountValue; // 满减金额（分）或折扣（DISCOUNT 时 *100）
    private Integer validDays;     // 有效期（天），0/空 = 永久；与 expireAt 二选一，优先 validDays
    private Long storeId;      // 适用门店
    private String expireAt;   // yyyy-MM-dd，可选（已配置 validDays 时忽略）
    private Integer grantTimes; // 赠送次卡次数：type=CARD 或 grantTimes>0 时，兑换后直接发卡
    private String scope;    // 使用范围：ALL 无限制 / RECHARGE 仅限次卡充值 / SPOT 仅限普通消费（默认 ALL）
    private Long userId;     // 「卡券发送」目标用户（后台直接发券给指定用户时使用）
}

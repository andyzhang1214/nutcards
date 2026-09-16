package com.nutcards.admin.dto;

import lombok.Data;

/**
 * 用户次卡增减请求
 * op = add    给用户增加次卡（充值/发卡），生成充值订单与流水
 * op = reduce 核销扣减次卡（到店消费），生成核销流水
 */
@Data
public class CardAdjustReq {

    private String op;          // add / reduce
    private int times;          // 次数
    private Integer amount;     // 金额（分），add 时可选
    private String expireAt;    // 有效期 yyyy-MM-dd，add 时可选
    private String cardName;    // 卡名，add 时可选
    private String service;     // 服务类型，add 时可选
    private Long storeId;       // 门店，add 时可选
    private Boolean permanent;  // 永久有效（true 时 expireAt 置空，add 时可选）
}

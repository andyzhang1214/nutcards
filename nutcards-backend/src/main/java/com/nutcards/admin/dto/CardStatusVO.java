package com.nutcards.admin.dto;

import lombok.Data;

/**
 * 用户次卡状态 —— 返回给小程序 banner 显示
 */
@Data
public class CardStatusVO {

    private boolean hasCard;      // 是否有有效次卡
    private String cardName;      // 卡名
    private int remainTimes;      // 剩余次数
    private int totalTimes;       // 总次数
    private int usedTimes;        // 已用次数
    private String service;       // 服务类型
    private String expireAt;      // 有效期
    private String status;        // ACTIVE / EXPIRED
}

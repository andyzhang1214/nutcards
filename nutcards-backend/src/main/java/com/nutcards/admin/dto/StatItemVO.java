package com.nutcards.admin.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 按周期聚合的统计项（日/周/月/年通用）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StatItemVO {

    private String period;       // 周期 key：yyyy-MM-dd / yyyy-Www / yyyy-MM / yyyy
    private int orderCount;      // 订单 / 笔数
    private int totalTimes;      // 次数（售出次数 or 核销人次）
    private long totalAmount;    // 金额合计（分）
}

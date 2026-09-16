package com.nutcards.admin.dto;

import lombok.Data;
import java.math.BigDecimal;

/** 赏金排行榜单项：用户（手机号）+ 累计赏金 */
@Data
public class LeaderboardItem {
    private String phone;
    private String userName;
    private BigDecimal total;
    private int rank; // 名次，由调用方填充

    public LeaderboardItem(String phone, String userName, BigDecimal total) {
        this.phone = phone;
        this.userName = userName;
        this.total = total;
    }
}
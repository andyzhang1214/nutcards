package com.nutcards.admin.dto;

import lombok.Data;
import java.util.List;

/** 排行榜单个标签分组：标签名 + 该标签下的用户排名 */
@Data
public class LeaderboardGroup {
    private String label;
    private List<LeaderboardItem> rankings;
    public LeaderboardGroup(String label, List<LeaderboardItem> rankings) {
        this.label = label;
        this.rankings = rankings;
    }
}
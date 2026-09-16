package com.nutcards.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 我的赏金：管理员后台按用户手机号增加的赏金明细；小程序按登录用户手机号查询，排行榜按用户聚合 */
@Entity
@Table(name = "user_bounty")
@Data
@NoArgsConstructor
public class UserBounty {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String phone;      // 用户手机号（关联 users.phone）
    private String userName;   // 用户昵称/名称（排行榜展示）
    private String label;      // 赏金标签，如「水果标」
    private BigDecimal amount; // 赏金数值
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
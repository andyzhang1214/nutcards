package com.nutcards.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/** 赏金任务：管理员后台配置，前端赏金页以文字列表展示（不再展示图片） */
@Entity
@Table(name = "bounty")
@Data
@NoArgsConstructor
public class Bounty {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;       // 任务标题
    private String subtitle;    // 小标题/分组
    private String reward;      // 奖励文字
    @Lob
    private String description; // 任务内容（可多行）
    private String status;      // 启用 / 停用（前端展示全部，仅作标记）
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (status == null) status = "DISABLED";
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
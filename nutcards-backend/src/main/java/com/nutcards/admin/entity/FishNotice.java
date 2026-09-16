package com.nutcards.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/** 本周鱼讯：管理端推送的长文本公告（支持 emoji 与换行） */
@Entity
@Table(name = "fish_notice")
@Data
@NoArgsConstructor
public class FishNotice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;       // 标题，如「本周路亚鱼情」

    @Column(length = 4000)
    private String content;     // 正文（长文本，可含 emoji / 换行）

    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}

package com.nutcards.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

/**
 * 卡券分享/发送记录（仅后台管理系统查看）。
 * channel: LINK（复制链接）/ IMAGE（生成图片）
 */
@Entity
@Table(name = "share_record")
@Data
@NoArgsConstructor
public class ShareRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String type;        // CARD 次卡 / COUPON 优惠券
    private Long targetId;      // card_product.id 或 coupon.id
    private String targetName;  // 名称快照
    private String channel;     // LINK / IMAGE
    private String shareUrl;    // 分享链接
    private String imagePath;   // 生成图片的访问路径（channel=IMAGE 时）
    private String operator;    // 操作人（管理员）
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}

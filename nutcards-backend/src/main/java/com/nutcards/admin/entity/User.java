package com.nutcards.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Data
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true)
    private String openid;

    private String nickname;
    private String avatar;
    private String phone;
    private String level; // 普通会员 / 黄金会员 ...
    private Long storeId;  // 所属门店

    private LocalDateTime createdAt;
    private LocalDateTime deletedAt; // NULL=正常，非NULL=已注销

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}

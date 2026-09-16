package com.nutcards.admin.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "member_card")
@Data
@NoArgsConstructor
public class MemberCard {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long userId;
    private String userName;
    private Long storeId;     // 所属门店
    private String name;       // 卡名，如「10次卡」
    private String service;    // 服务类型，如「路亚垂钓」
    private int totalTimes;    // 总次数
    private int usedTimes;     // 已用次数
    private int remainTimes;   // 剩余次数
    private int price;         // 金额（分）
    private LocalDate expireAt;
    private String status;     // ACTIVE / EXPIRED
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (remainTimes == 0) remainTimes = totalTimes - usedTimes;
        if (status == null) status = "ACTIVE";
    }
}

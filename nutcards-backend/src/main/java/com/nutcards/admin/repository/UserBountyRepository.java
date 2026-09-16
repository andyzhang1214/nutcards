package com.nutcards.admin.repository;

import com.nutcards.admin.entity.UserBounty;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface UserBountyRepository extends JpaRepository<UserBounty, Long> {

    List<UserBounty> findByPhoneOrderByIdDesc(String phone);

    List<UserBounty> findAllByOrderByIdDesc();

    /** 按时间范围查询（用于排行榜按周/月/年统计） */
    List<UserBounty> findAllByCreatedAtAfter(LocalDateTime since);
}
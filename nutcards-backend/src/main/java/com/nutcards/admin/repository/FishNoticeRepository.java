package com.nutcards.admin.repository;

import com.nutcards.admin.entity.FishNotice;
import org.springframework.data.jpa.repository.JpaRepository;

/** 鱼讯：按创建时间倒序查询（最新在前） */
public interface FishNoticeRepository extends JpaRepository<FishNotice, Long> {
}

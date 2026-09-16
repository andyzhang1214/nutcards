package com.nutcards.admin.repository;

import com.nutcards.admin.entity.ConsumeRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ConsumeRecordRepository extends JpaRepository<ConsumeRecord, Long> {

    List<ConsumeRecord> findByUserIdOrderByCreatedAtDesc(Long userId);
}

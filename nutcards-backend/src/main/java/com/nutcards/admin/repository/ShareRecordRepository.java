package com.nutcards.admin.repository;

import com.nutcards.admin.entity.ShareRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShareRecordRepository extends JpaRepository<ShareRecord, Long> {

    List<ShareRecord> findAllByOrderByCreatedAtDesc();

    Page<ShareRecord> findAllByOrderByCreatedAtDesc(Pageable pageable);
}

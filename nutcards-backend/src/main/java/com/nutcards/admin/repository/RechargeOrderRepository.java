package com.nutcards.admin.repository;

import com.nutcards.admin.entity.RechargeOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RechargeOrderRepository extends JpaRepository<RechargeOrder, Long> {

    List<RechargeOrder> findByPayStatus(String payStatus);

    Optional<RechargeOrder> findByOrderNo(String orderNo);

    List<RechargeOrder> findByUserIdOrderByCreatedAtDesc(Long userId);

    Page<RechargeOrder> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<RechargeOrder> findByUserIdAndPayStatusAndTransactionIdIsNotNullOrderByCreatedAtDesc(Long userId, String payStatus, Pageable pageable);
}

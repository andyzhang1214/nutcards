package com.nutcards.admin.repository;

import com.nutcards.admin.entity.Coupon;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CouponRepository extends JpaRepository<Coupon, Long> {

    List<Coupon> findByUserId(Long userId);

    List<Coupon> findByStoreId(Long storeId);

    Page<Coupon> findByStoreId(Long storeId, Pageable pageable);

    List<Coupon> findByStatus(String status);

    Optional<Coupon> findByCode(String code);
}

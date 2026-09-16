package com.nutcards.admin.repository;

import com.nutcards.admin.entity.MemberCard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MemberCardRepository extends JpaRepository<MemberCard, Long> {

    List<MemberCard> findByUserId(Long userId);

    Optional<MemberCard> findByUserIdAndStatus(Long userId, String status);

    List<MemberCard> findByStoreId(Long storeId);
}

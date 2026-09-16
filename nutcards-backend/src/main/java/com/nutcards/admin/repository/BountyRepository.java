package com.nutcards.admin.repository;

import com.nutcards.admin.entity.Bounty;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BountyRepository extends JpaRepository<Bounty, Long> {
    List<Bounty> findAllByOrderByIdDesc();
    Optional<Bounty> findFirstByStatus(String status);
}
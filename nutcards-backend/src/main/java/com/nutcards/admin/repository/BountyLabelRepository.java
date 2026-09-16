package com.nutcards.admin.repository;

import com.nutcards.admin.entity.BountyLabel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BountyLabelRepository extends JpaRepository<BountyLabel, Long> {
    List<BountyLabel> findAllByOrderByIdAsc();
    Optional<BountyLabel> findByName(String name);
    boolean existsByName(String name);
}
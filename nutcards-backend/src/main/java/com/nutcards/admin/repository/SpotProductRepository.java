package com.nutcards.admin.repository;

import com.nutcards.admin.entity.SpotProduct;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SpotProductRepository extends JpaRepository<SpotProduct, Long> {
    List<SpotProduct> findAllByOrderByIdAsc();
}
package com.nutcards.admin.repository;

import com.nutcards.admin.entity.CardProduct;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CardProductRepository extends JpaRepository<CardProduct, Long> {

    List<CardProduct> findByStatus(String status);
}

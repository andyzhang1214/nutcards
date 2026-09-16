package com.nutcards.admin.repository;

import com.nutcards.admin.entity.Store;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoreRepository extends JpaRepository<Store, Long> {
}

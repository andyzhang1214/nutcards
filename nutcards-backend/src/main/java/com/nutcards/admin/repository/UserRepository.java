package com.nutcards.admin.repository;

import com.nutcards.admin.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByOpenid(String openid);

    boolean existsByOpenid(String openid);

    List<User> findByNicknameContaining(String keyword);

    List<User> findByStoreId(Long storeId);
}

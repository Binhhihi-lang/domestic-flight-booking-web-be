package com.example.domesticflightbookingwebbackend.repository;

import com.example.domesticflightbookingwebbackend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmailAndIsDeletedFalse(String email);

    Optional<User> findByGoogleIdAndIsDeletedFalse(String googleId);

    boolean existsByEmailAndIsDeletedFalse(String email);

    /** Nạp kèm role để dùng được ngoài transaction (vd. listener gửi email chạy async sau commit). */
    @Query("select u from User u left join fetch u.role where u.id = :id")
    Optional<User> findWithRoleById(@Param("id") Long id);

    /** Lấy danh sách người dùng đang hoạt động theo tập tên role (dùng để gửi thông báo vận hành cho STAFF/ADMIN). */
    List<User> findByRoleNameInAndIsActiveTrueAndIsDeletedFalse(Collection<String> roleNames);
}

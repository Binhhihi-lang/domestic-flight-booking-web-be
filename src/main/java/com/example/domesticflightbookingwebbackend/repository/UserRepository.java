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

    /** Nạp kèm roles để dùng được ngoài transaction (vd. listener gửi email chạy async sau commit). */
    @Query("select u from User u left join fetch u.roles where u.id = :id")
    Optional<User> findWithRoleById(@Param("id") Long id);

    /** Lấy user đang hoạt động có ít nhất một role trong tập tên (dùng gửi thông báo vận hành cho STAFF/ADMIN). */
    @Query("select distinct u from User u join u.roles r where r.name in :roleNames "
            + "and u.isActive = true and u.isDeleted = false")
    List<User> findByRoleNameInAndIsActiveTrueAndIsDeletedFalse(@Param("roleNames") Collection<String> roleNames);

    /** Id các user (chưa xóa mềm) đang giữ role — dùng để xoá cache quyền khi đổi quyền của role. */
    @Query("select distinct u.id from User u join u.roles r where r.id = :roleId and u.isDeleted = false")
    List<Long> findIdsByRoleId(@Param("roleId") Long roleId);

    /** Id các user có quyền nào đó trong tập permission (qua bất kỳ role nào). */
    @Query("select distinct u.id from User u join u.roles r join r.permissions p "
            + "where p.id in :permissionIds and u.isDeleted = false")
    List<Long> findIdsByPermissionIds(@Param("permissionIds") Collection<Long> permissionIds);

    @Query("select count(distinct u) from User u join u.roles r where r.id = :roleId and u.isDeleted = false")
    long countByRoleId(@Param("roleId") Long roleId);

    /** Số ADMIN đang hoạt động (chống khóa / hạ quyền ADMIN cuối cùng). */
    @Query("select count(distinct u) from User u join u.roles r where r.name = 'ADMIN' "
            + "and u.isActive = true and u.isDeleted = false")
    long countActiveAdmins();

    /** User theo danh sách id, nạp kèm roles (xử lý hàng loạt). */
    @Query("select distinct u from User u left join fetch u.roles where u.id in :ids and u.isDeleted = false")
    List<User> findAllWithRolesByIdIn(@Param("ids") Collection<Long> ids);
}

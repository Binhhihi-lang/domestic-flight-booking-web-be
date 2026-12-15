package com.example.domesticflightbookingwebbackend.repository;

import com.example.domesticflightbookingwebbackend.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByName(String name);

    boolean existsByName(String name);

    List<Role> findByNameIn(Collection<String> names);

    /** Nạp kèm permissions để đọc chi tiết / so sánh quyền. */
    @Query("select distinct r from Role r left join fetch r.permissions where r.id = :id")
    Optional<Role> findWithPermissionsById(@Param("id") Long id);

    @Query("select distinct r from Role r left join fetch r.permissions where r.id in :ids")
    List<Role> findAllWithPermissionsByIdIn(@Param("ids") Collection<Long> ids);
}

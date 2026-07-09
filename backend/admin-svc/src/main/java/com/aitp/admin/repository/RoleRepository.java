package com.aitp.admin.repository;

import com.aitp.admin.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.Set;

@Repository
public interface RoleRepository extends JpaRepository<Role, String> {

    Optional<Role> findByCode(String code);

    @Query("SELECT r.code FROM Role r JOIN r.permissions p WHERE p.code = :permission")
    Set<String> findRoleCodesByPermission(@Param("permission") String permission);
}

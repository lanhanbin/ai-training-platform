package com.aitp.admin.repository;

import com.aitp.admin.entity.Permission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Set;

@Repository
public interface PermissionRepository extends JpaRepository<Permission, String> {

    @Query(value = """
            SELECT DISTINCT p.code FROM permissions p
            JOIN role_permissions rp ON p.id = rp.permission_id
            JOIN roles r ON r.id = rp.role_id
            WHERE r.code = :roleCode
            """, nativeQuery = true)
    Set<String> findCodesByRoleCode(@Param("roleCode") String roleCode);

    @Query(value = """
            SELECT DISTINCT p.code FROM permissions p
            JOIN role_permissions rp ON p.id = rp.permission_id
            JOIN roles r ON r.id = rp.role_id
            JOIN user_roles ur ON ur.role_id = r.id
            WHERE ur.user_id = :userId
            """, nativeQuery = true)
    Set<String> findCodesByUserId(@Param("userId") String userId);
}

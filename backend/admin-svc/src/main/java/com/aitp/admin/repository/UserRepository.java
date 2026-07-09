package com.aitp.admin.repository;

import com.aitp.admin.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, String> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    long countByRole(String role);

    long countByRoleAndStatus(String role, Short status);

    long countByStatus(Short status);

    @Query("SELECT u.role, COUNT(u) FROM User u GROUP BY u.role")
    List<Object[]> countByRoles();

    @Query("SELECT COUNT(u) FROM User u WHERE u.createdAt >= :since")
    long countCreatedSince(@Param("since") LocalDateTime since);

    @Query("SELECT COUNT(u) FROM User u WHERE u.lastLoginAt >= :since")
    long countActiveSince(@Param("since") LocalDateTime since);

    @Query(value = "SELECT DATE(last_login_at), COUNT(*) FROM users WHERE last_login_at >= :since GROUP BY DATE(last_login_at) ORDER BY DATE(last_login_at)", nativeQuery = true)
    List<Object[]> dailyActiveUsers(@Param("since") LocalDateTime since);
}

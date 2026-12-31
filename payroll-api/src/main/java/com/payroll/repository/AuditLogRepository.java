package com.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.payroll.entity.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Integer> {

    List<AuditLog> findByTargetOrderByPerformedAtAsc(String target);

    // @EntityGraph charge l'utilisateur et son employé en une seule requête
    @EntityGraph(attributePaths = {"user", "user.employee"})
    List<AuditLog> findByTargetOrderByIdAsc(String target);

    @EntityGraph(attributePaths = {"user", "user.employee"})
    List<AuditLog> findTop500ByOrderByIdDesc();
}
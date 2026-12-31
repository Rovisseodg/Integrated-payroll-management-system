package com.payroll.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.payroll.entity.Validation;
import com.payroll.enums.Decision;
import com.payroll.enums.ValidationLevel;

public interface ValidationRepository extends JpaRepository<Validation, Integer> {

    List<Validation> findByPayrollFileIdOrderByValidatedAtAsc(Integer payrollFileId);

    boolean existsByPayrollFileIdAndLevelAndDecision(Integer payrollFileId, ValidationLevel level,
                                                     Decision decision);

    // La décision la plus récente d'un niveau donné pour un dossier
    Optional<Validation> findFirstByPayrollFileIdAndLevelOrderByValidatedAtDescIdDesc(
            Integer payrollFileId, ValidationLevel level);
}
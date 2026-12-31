package com.payroll.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.payroll.entity.PayrollFile;

public interface PayrollFileRepository extends JpaRepository<PayrollFile, Integer> {

    boolean existsByEmployeeIdAndPeriod(Integer employeeId, String period);

    Optional<PayrollFile> findByEmployeeIdAndPeriod(Integer employeeId, String period);

    @Query("select p from PayrollFile p join fetch p.employee order by p.id")
    List<PayrollFile> findAllWithEmployee();
}
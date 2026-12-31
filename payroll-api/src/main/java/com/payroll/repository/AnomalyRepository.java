package com.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.payroll.entity.Anomaly;
import com.payroll.enums.AnomalyStatus;

public interface AnomalyRepository extends JpaRepository<Anomaly, Integer> {

    List<Anomaly> findAllByOrderByIdAsc();

    List<Anomaly> findByStatusOrderByIdAsc(AnomalyStatus status);

    List<Anomaly> findByEmployeeIdOrderByIdAsc(Integer employeeId);

    List<Anomaly> findByPayrollFileId(Integer payrollFileId);
}
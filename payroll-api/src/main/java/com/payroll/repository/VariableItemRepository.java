package com.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.payroll.entity.VariableItem;

public interface VariableItemRepository extends JpaRepository<VariableItem, Integer> {

    List<VariableItem> findByPayrollFileId(Integer payrollFileId);

    List<VariableItem> findByEmployeeId(Integer employeeId);

    boolean existsByPayrollFileId(Integer payrollFileId);
}
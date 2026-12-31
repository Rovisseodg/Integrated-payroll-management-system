package com.payroll.repository;

import com.payroll.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface EmployeeRepository extends JpaRepository<Employee, Integer> {
    @Query("select e from Employee e join fetch e.department order by e.id")
    List<Employee> findAllWithDepartment();
    
    long countByDepartmentId(Integer departmentId);
}

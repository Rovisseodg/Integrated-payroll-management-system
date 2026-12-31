package com.payroll.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.payroll.entity.AppUser;
import com.payroll.enums.Role;

public interface AppUserRepository extends JpaRepository<AppUser, Integer> {

    Optional<AppUser> findByUsername(String username);

    boolean existsByUsername(String username);

    List<AppUser> findByRole(Role role);

    long countByRole(Role role);

    // Les responsables d'un département donné (le chemin employee -> department -> id)
    List<AppUser> findByRoleAndEmployee_Department_Id(Role role, Integer departmentId);

    // Le compte lié à un employé, s'il en a un
    Optional<AppUser> findByEmployee_Id(Integer employeeId);
}
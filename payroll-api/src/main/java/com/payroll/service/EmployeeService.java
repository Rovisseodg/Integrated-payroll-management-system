package com.payroll.service;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.payroll.dto.EmployeeDto;
import com.payroll.dto.EmployeeRequest;
import com.payroll.entity.Department;
import com.payroll.entity.Employee;
import com.payroll.repository.DepartmentRepository;
import com.payroll.repository.EmployeeRepository;

@Service
public class EmployeeService {

    private final EmployeeRepository employees;
    private final DepartmentRepository departments;

    public EmployeeService(EmployeeRepository employees, DepartmentRepository departments) {
        this.employees = employees;
        this.departments = departments;
    }

    @Transactional(readOnly = true)
    public List<EmployeeDto> findAll() {
        return employees.findAllWithDepartment().stream().map(EmployeeDto::from).toList();
    }

    // Recherche par texte (matricule, nom, e-mail) et par état (null = tous)
    @Transactional(readOnly = true)
    public List<EmployeeDto> search(String text, Boolean active) {
        String needle = text == null ? "" : text.trim().toLowerCase();
        return employees.findAllWithDepartment().stream()
                .filter(e -> active == null || e.isActive() == active)
                .filter(e -> needle.isEmpty()
                        || (e.getEmployeeNumber() + " " + e.getFirstName() + " " + e.getLastName()
                                + " " + e.getEmail()).toLowerCase().contains(needle))
                .map(EmployeeDto::from).toList();
    }

    @Transactional(readOnly = true)
    public EmployeeDto findById(Integer id) {
        return EmployeeDto.from(getOrThrow(id));
    }

    // Les valeurs actuelles d'un employé, pour pré-remplir le formulaire de modification
    @Transactional(readOnly = true)
    public EmployeeRequest toRequest(Integer id) {
        Employee e = getOrThrow(id);
        return new EmployeeRequest(e.getEmployeeNumber(), e.getLastName(), e.getFirstName(), e.getEmail(),
                e.getDepartment().getId(), e.getJobTitle(), e.getBaseSalary());
    }

    @Transactional
    public EmployeeDto create(EmployeeRequest request) {
        Employee employee = new Employee();
        apply(employee, request);
        return EmployeeDto.from(saveChecked(employee));
    }

    @Transactional
    public EmployeeDto update(Integer id, EmployeeRequest request) {
        Employee employee = getOrThrow(id);
        apply(employee, request);
        return EmployeeDto.from(saveChecked(employee));
    }

    // Désactivation (soft delete) : on garde l'historique de paie
    @Transactional
    public void deactivate(Integer id) {
        getOrThrow(id).setActive(false);
    }

    @Transactional
    public void activate(Integer id) {
        getOrThrow(id).setActive(true);
    }

    private Employee getOrThrow(Integer id) {
        return employees.findById(id).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Employé introuvable : " + id));
    }

    private Employee saveChecked(Employee employee) {
        try {
            return employees.saveAndFlush(employee);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce matricule ou cette adresse e-mail est déjà utilisé");
        }
    }

    private void apply(Employee employee, EmployeeRequest r) {
        Department department = departments.findById(r.departmentId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Département introuvable : " + r.departmentId()));
        employee.setEmployeeNumber(r.employeeNumber());
        employee.setLastName(r.lastName());
        employee.setFirstName(r.firstName());
        employee.setEmail(r.email());
        employee.setDepartment(department);
        employee.setJobTitle(r.jobTitle());
        employee.setBaseSalary(r.baseSalary());
    }
}
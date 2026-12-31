package com.payroll.service;

import java.util.Comparator;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.payroll.dto.DepartmentDto;
import com.payroll.dto.DepartmentRequest;
import com.payroll.dto.DepartmentSummary;
import com.payroll.entity.Department;
import com.payroll.repository.DepartmentRepository;
import com.payroll.repository.EmployeeRepository;

@Service
public class DepartmentService {

    private final DepartmentRepository departments;
    private final EmployeeRepository employees;

    public DepartmentService(DepartmentRepository departments, EmployeeRepository employees) {
        this.departments = departments;
        this.employees = employees;
    }

    @Transactional(readOnly = true)
    public List<DepartmentDto> findAll() {
        return departments.findAll().stream()
                .sorted(Comparator.comparing(Department::getId))
                .map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<DepartmentSummary> summaries() {
        return departments.findAll().stream()
                .sorted(Comparator.comparing(Department::getId))
                .map(d -> new DepartmentSummary(d.getId(), d.getName(), employees.countByDepartmentId(d.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public DepartmentDto findById(Integer id) {
        return toDto(getOrThrow(id));
    }

    @Transactional
    public DepartmentDto create(DepartmentRequest request) {
        Department department = new Department();
        department.setName(request.name().trim());
        return toDto(saveChecked(department));
    }

    @Transactional
    public DepartmentDto rename(Integer id, DepartmentRequest request) {
        Department department = getOrThrow(id);
        department.setName(request.name().trim());
        return toDto(saveChecked(department));
    }

    @Transactional
    public void delete(Integer id) {
        Department department = getOrThrow(id);
        try {
            departments.delete(department);
            departments.flush(); // force la vérification des liens ici, pour pouvoir répondre clairement
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce département est utilisé (employés ou responsable) : suppression impossible");
        }
    }

    private Department getOrThrow(Integer id) {
        return departments.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Département introuvable : " + id));
    }

    private Department saveChecked(Department department) {
        try {
            return departments.saveAndFlush(department);
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un département porte déjà ce nom");
        }
    }

    private DepartmentDto toDto(Department d) {
        return new DepartmentDto(d.getId(), d.getName());
    }
}
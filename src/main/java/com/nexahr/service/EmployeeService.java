package com.nexahr.service;

import com.nexahr.ai.AiAssistantService;
import com.nexahr.dto.EmployeeRequest;
import com.nexahr.dto.EmployeeResponse;
import com.nexahr.entity.Employee;
import com.nexahr.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final AiAssistantService aiAssistantService;

    // ── CREATE ────────────────────────────────────────────────────────────────

    @Transactional
    public EmployeeResponse createEmployee(EmployeeRequest request) {
        log.info("Creating employee: name={}, dept={}", request.getName(), request.getDepartment());

        String aiBio = aiAssistantService.generateEmployeeBio(
                request.getName(), request.getRole(), request.getDepartment());

        Employee employee = Employee.builder()
                .name(request.getName())
                .department(request.getDepartment())
                .role(request.getRole())
                .salary(request.getSalary())
                .aiBio(aiBio)
                .build();

        Employee saved = employeeRepository.save(employee);
        log.info("Employee created: id={}, name={}", saved.getId(), saved.getName());
        return toResponse(saved);
    }

    // ── READ ALL ──────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<EmployeeResponse> getAllEmployees() {
        log.debug("Fetching all employees");
        return employeeRepository.findAll()
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    // ── READ BY ID ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public EmployeeResponse getEmployeeById(Long id) {
        log.debug("Fetching employee id={}", id);
        return toResponse(findByIdOrThrow(id));
    }

    // ── SEARCH BY NAME ────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<EmployeeResponse> searchByName(String name) {
        log.debug("Searching employees by name={}", name);
        return employeeRepository.findByNameContainingIgnoreCase(name)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    // ── FILTER BY DEPARTMENT ──────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<EmployeeResponse> getByDepartment(String department) {
        log.debug("Fetching employees by department={}", department);
        return employeeRepository.findByDepartmentIgnoreCase(department)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    // ── UPDATE ────────────────────────────────────────────────────────────────

    @Transactional
    public EmployeeResponse updateEmployee(Long id, EmployeeRequest request) {
        log.info("Updating employee id={}", id);
        Employee employee = findByIdOrThrow(id);
        employee.setName(request.getName());
        employee.setDepartment(request.getDepartment());
        employee.setRole(request.getRole());
        employee.setSalary(request.getSalary());
        employee.setAiBio(aiAssistantService.generateEmployeeBio(
                request.getName(), request.getRole(), request.getDepartment()));
        Employee saved = employeeRepository.save(employee);
        log.info("Employee updated: id={}", id);
        return toResponse(saved);
    }

    // ── DELETE ────────────────────────────────────────────────────────────────

    @Transactional
    public void deleteEmployee(Long id) {
        Employee emp = findByIdOrThrow(id);
        employeeRepository.delete(emp);
        log.info("Employee deleted: id={}, name={}", id, emp.getName());
    }

    // ── ASK AI ABOUT SPECIFIC EMPLOYEE ────────────────────────────────────────

    public String askAboutEmployee(Long id, String question) {
        return aiAssistantService.askAboutEmployee(id, question);
    }

    // ── HELPERS ───────────────────────────────────────────────────────────────

    private Employee findByIdOrThrow(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Employee not found with id: " + id));
    }

    public EmployeeResponse toResponse(Employee e) {
        return EmployeeResponse.builder()
                .id(e.getId())
                .name(e.getName())
                .department(e.getDepartment())
                .role(e.getRole())
                .salary(e.getSalary())
                .aiBio(e.getAiBio())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

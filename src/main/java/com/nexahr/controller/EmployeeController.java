package com.nexahr.controller;

import com.nexahr.dto.EmployeeRequest;
import com.nexahr.dto.EmployeeResponse;
import com.nexahr.service.EmployeeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
@Slf4j
public class EmployeeController {

    private final EmployeeService employeeService;

    // POST /api/employees
    @PostMapping
    public ResponseEntity<EmployeeResponse> createEmployee(
            @Valid @RequestBody EmployeeRequest request) {
        log.info("POST /api/employees - creating: {}", request.getName());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(employeeService.createEmployee(request));
    }

    // GET /api/employees
    @GetMapping
    public ResponseEntity<List<EmployeeResponse>> getAllEmployees() {
        return ResponseEntity.ok(employeeService.getAllEmployees());
    }

    // GET /api/employees/{id}
    @GetMapping("/{id}")
    public ResponseEntity<EmployeeResponse> getEmployeeById(@PathVariable Long id) {
        return ResponseEntity.ok(employeeService.getEmployeeById(id));
    }

    // GET /api/employees/search?name=sarah
    @GetMapping("/search")
    public ResponseEntity<List<EmployeeResponse>> searchByName(@RequestParam String name) {
        return ResponseEntity.ok(employeeService.searchByName(name));
    }

    // GET /api/employees/department/{dept}
    @GetMapping("/department/{department}")
    public ResponseEntity<List<EmployeeResponse>> getByDepartment(
            @PathVariable String department) {
        return ResponseEntity.ok(employeeService.getByDepartment(department));
    }

    // PUT /api/employees/{id}
    @PutMapping("/{id}")
    public ResponseEntity<EmployeeResponse> updateEmployee(
            @PathVariable Long id,
            @Valid @RequestBody EmployeeRequest request) {
        log.info("PUT /api/employees/{}", id);
        return ResponseEntity.ok(employeeService.updateEmployee(id, request));
    }

    // DELETE /api/employees/{id}
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEmployee(@PathVariable Long id) {
        log.info("DELETE /api/employees/{}", id);
        employeeService.deleteEmployee(id);
        return ResponseEntity.noContent().build();
    }

    // POST /api/employees/{id}/ask
    @PostMapping("/{id}/ask")
    public ResponseEntity<Map<String, String>> askAboutEmployee(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        String question = body.get("question");
        log.info("AI ask about employee id={}: '{}'", id, question);
        String answer = employeeService.askAboutEmployee(id, question);
        return ResponseEntity.ok(Map.of("answer", answer));
    }
}

package com.nexahr.ai;

import com.nexahr.dto.DepartmentStats;
import com.nexahr.entity.Employee;
import com.nexahr.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Builds a rich database snapshot as context for the Ollama AI.
 * This implements a RAG-style approach: fetch real data first, then let AI synthesize.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DatabaseContextService {

    private final EmployeeRepository employeeRepository;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * Build complete DB context snapshot for AI prompt injection.
     */
    @Transactional(readOnly = true)
    public String buildFullContext() {
        log.debug("Building full DB context for AI prompt");

        long totalCount = employeeRepository.count();
        if (totalCount == 0) {
            return "DATABASE CONTEXT:\n- No employees currently in the database.";
        }

        StringBuilder ctx = new StringBuilder();
        ctx.append("=== LIVE DATABASE CONTEXT (PostgreSQL - nexahroledb) ===\n\n");

           // ── Global Stats ─────────────────────────────────────────────────────
        Double avgSalary = employeeRepository.findAverageSalary();
        Double maxSalary = employeeRepository.findMaxSalary();
        Double minSalary = employeeRepository.findMinSalary();
        Double totalSalary = employeeRepository.findTotalSalary();

        ctx.append("SUMMARY STATISTICS:\n");
        ctx.append(String.format("  - Total Employees: %d\n", totalCount));
        ctx.append(String.format("  - Average Salary: $%.2f\n", avgSalary != null ? avgSalary : 0));
        ctx.append(String.format("  - Highest Salary: $%.2f\n", maxSalary != null ? maxSalary : 0));
        ctx.append(String.format("  - Lowest Salary: $%.2f\n", minSalary != null ? minSalary : 0));
        ctx.append(String.format("  - Total Payroll: $%.2f\n", totalSalary != null ? totalSalary : 0));
        ctx.append("\n");

        // ── Department Stats ──────────────────────────────────────────────────
        List<Object[]> deptStats = employeeRepository.findDepartmentStats();
        ctx.append("DEPARTMENT BREAKDOWN:\n");
        for (Object[] row : deptStats) {
            String dept = (String) row[0];
            Long count = (Long) row[1];
            Double avg = (Double) row[2];
            Double max = (Double) row[3];
            Double min = (Double) row[4];
            ctx.append(String.format("  - %s: %d employees | avg: $%.0f | max: $%.0f | min: $%.0f\n",
                    dept, count, avg != null ? avg : 0, max != null ? max : 0, min != null ? min : 0));
        }
        ctx.append("\n");

        // ── Top Earner ────────────────────────────────────────────────────────
        Optional<Employee> topEarner = employeeRepository.findTopBySalary();
        topEarner.ifPresent(e -> {
            ctx.append("HIGHEST PAID EMPLOYEE:\n");
            ctx.append(String.format("  - Name: %s | Dept: %s | Role: %s | Salary: $%.2f\n\n",
                    e.getName(), e.getDepartment(), e.getRole(), e.getSalary()));
        });

        // ── Lowest Earner ─────────────────────────────────────────────────────
        Optional<Employee> bottomEarner = employeeRepository.findBottomBySalary();
        bottomEarner.ifPresent(e -> {
            ctx.append("LOWEST PAID EMPLOYEE:\n");
            ctx.append(String.format("  - Name: %s | Dept: %s | Role: %s | Salary: $%.2f\n\n",
                    e.getName(), e.getDepartment(), e.getRole(), e.getSalary()));
        });

        // ── Latest Employee ───────────────────────────────────────────────────
        Optional<Employee> latest = employeeRepository.findLatestEmployee();
        latest.ifPresent(e -> {
            ctx.append("LATEST ADDED EMPLOYEE:\n");
            ctx.append(String.format("  - Name: %s | Dept: %s | Role: %s | Joined: %s\n\n",
                    e.getName(), e.getDepartment(), e.getRole(),
                    e.getCreatedAt() != null ? e.getCreatedAt().format(FMT) : "N/A"));
        });

        // ── Employees this month ──────────────────────────────────────────────
        LocalDateTime startOfMonth = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0);
        List<Employee> thisMonth = employeeRepository.findEmployeesJoinedSince(startOfMonth);
        ctx.append(String.format("EMPLOYEES JOINED THIS MONTH: %d\n", thisMonth.size()));
        if (!thisMonth.isEmpty()) {
            thisMonth.forEach(e -> ctx.append(String.format("  - %s (%s)\n", e.getName(), e.getDepartment())));
        }
        ctx.append("\n");

        // ── Full Employee List ────────────────────────────────────────────────
        List<Employee> all = employeeRepository.findAllOrderByCreatedAtDesc();
        ctx.append("ALL EMPLOYEES (ordered by date joined, newest first):\n");
        for (Employee e : all) {
            ctx.append(String.format("  [ID:%d] %s | %s | %s | $%.2f/yr | Joined: %s\n",
                    e.getId(), e.getName(), e.getDepartment(),
                    e.getRole() != null ? e.getRole() : "N/A",
                    e.getSalary(),
                    e.getCreatedAt() != null ? e.getCreatedAt().format(FMT) : "N/A"));
        }
        ctx.append("\n=== END OF DATABASE CONTEXT ===");

        log.debug("DB context built: {} employees, {} departments", totalCount, deptStats.size());
        return ctx.toString();
    }

    /**
     * Build targeted context for a specific department query.
     */
    @Transactional(readOnly = true)
    public String buildDepartmentContext(String department) {
        List<Employee> emps = employeeRepository.findByDepartmentIgnoreCase(department);
        if (emps.isEmpty()) {
            return String.format("No employees found in the '%s' department.", department);
        }

        StringBuilder ctx = new StringBuilder();
        ctx.append(String.format("DEPARTMENT: %s (%d employees)\n", department, emps.size()));
        double avg = emps.stream().mapToDouble(Employee::getSalary).average().orElse(0);
        ctx.append(String.format("Average Salary: $%.2f\n\n", avg));
        ctx.append("Members:\n");
        emps.forEach(e -> ctx.append(String.format("  - %s | %s | $%.2f\n",
                e.getName(), e.getRole() != null ? e.getRole() : "N/A", e.getSalary())));
        return ctx.toString();
    }

    /**
     * Detect the type of query from the user's message.
     */
    public QueryType detectQueryType(String message) {
        String lower = message.toLowerCase();

        if (containsAny(lower, "how many", "count", "total number", "number of", "how much employees",
                "quantity", "size of team", "team size", "how large")) {
            return QueryType.COUNT;
        }
        if (containsAny(lower, "average salary", "avg salary", "mean salary", "typical salary",
                "average pay", "avg pay")) {
            return QueryType.AVERAGE_SALARY;
        }
        if (containsAny(lower, "highest salary", "highest paid", "most paid", "top earner",
                "maximum salary", "richest", "best salary", "who earns most", "who makes most")) {
            return QueryType.HIGHEST_SALARY;
        }
        if (containsAny(lower, "lowest salary", "lowest paid", "minimum salary", "least paid",
                "who earns least", "cheapest")) {
            return QueryType.LOWEST_SALARY;
        }
        if (containsAny(lower, "department", "departments", "team", "teams", "division",
                "divisions", "groups", "units")) {
            return QueryType.DEPARTMENT;
        }
        if (containsAny(lower, "latest", "newest", "recent", "last added", "last joined",
                "just joined", "new employee", "recently hired")) {
            return QueryType.LATEST;
        }
        if (containsAny(lower, "this month", "current month", "joined this month",
                "hired this month", "month")) {
            return QueryType.THIS_MONTH;
        }
        if (containsAny(lower, "all employee", "list all", "show all", "everyone",
                "full list", "entire team", "whole team")) {
            return QueryType.LIST_ALL;
        }
        if (containsAny(lower, "salary", "pay", "compensation", "earnings", "payroll",
                "total salary", "total payroll")) {
            return QueryType.SALARY;
        }
        if (containsAny(lower, "role", "position", "title", "job", "designation")) {
            return QueryType.ROLE;
        }
        return QueryType.GENERAL;
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }

    public enum QueryType {
        COUNT, AVERAGE_SALARY, HIGHEST_SALARY, LOWEST_SALARY,
        DEPARTMENT, LATEST, THIS_MONTH, LIST_ALL, SALARY, ROLE, GENERAL
    }
}

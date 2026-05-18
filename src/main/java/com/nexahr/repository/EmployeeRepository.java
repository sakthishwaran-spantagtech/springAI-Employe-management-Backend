package com.nexahr.repository;

import com.nexahr.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    // ── Search ──────────────────────────────────────────────────────────────
    List<Employee> findByNameContainingIgnoreCase(String name);
    List<Employee> findByDepartmentIgnoreCase(String department);

    // ── Count ───────────────────────────────────────────────────────────────
    long countByDepartmentIgnoreCase(String department);

    // ── Aggregation ─────────────────────────────────────────────────────────
    @Query("SELECT AVG(e.salary) FROM Employee e")
    Double findAverageSalary();

    @Query("SELECT MAX(e.salary) FROM Employee e")
    Double findMaxSalary();

    @Query("SELECT MIN(e.salary) FROM Employee e")
    Double findMinSalary();

    @Query("SELECT SUM(e.salary) FROM Employee e")
    Double findTotalSalary();

    // ── Top salary ───────────────────────────────────────────────────────────
    @Query("SELECT e FROM Employee e ORDER BY e.salary DESC LIMIT 1")
    Optional<Employee> findTopBySalary();

    @Query("SELECT e FROM Employee e ORDER BY e.salary ASC LIMIT 1")
    Optional<Employee> findBottomBySalary();

    // ── Latest ───────────────────────────────────────────────────────────────
    @Query("SELECT e FROM Employee e ORDER BY e.createdAt DESC LIMIT 1")
    Optional<Employee> findLatestEmployee();

    @Query("SELECT e FROM Employee e ORDER BY e.createdAt DESC")
    List<Employee> findAllOrderByCreatedAtDesc();

    // ── Department stats ─────────────────────────────────────────────────────
    @Query("SELECT DISTINCT e.department FROM Employee e ORDER BY e.department")
    List<String> findAllDepartments();

    @Query("SELECT e.department, COUNT(e), AVG(e.salary), MAX(e.salary), MIN(e.salary) FROM Employee e GROUP BY e.department ORDER BY COUNT(e) DESC")
    List<Object[]> findDepartmentStats();

    // ── Salary range ─────────────────────────────────────────────────────────
    @Query("SELECT e FROM Employee e WHERE e.salary BETWEEN :min AND :max ORDER BY e.salary DESC")
    List<Employee> findBySalaryRange(@Param("min") Double min, @Param("max") Double max);

    @Query("SELECT e FROM Employee e WHERE e.salary > :threshold ORDER BY e.salary DESC")
    List<Employee> findBySalaryGreaterThan(@Param("threshold") Double threshold);

    // ── Date range ───────────────────────────────────────────────────────────
    @Query("SELECT e FROM Employee e WHERE e.createdAt >= :since ORDER BY e.createdAt DESC")
    List<Employee> findEmployeesJoinedSince(@Param("since") LocalDateTime since);

    // ── Top N by salary ──────────────────────────────────────────────────────
    @Query("SELECT e FROM Employee e ORDER BY e.salary DESC LIMIT :n")
    List<Employee> findTopNBySalary(@Param("n") int n);

    // ── Role search ──────────────────────────────────────────────────────────
    List<Employee> findByRoleContainingIgnoreCase(String role);
}

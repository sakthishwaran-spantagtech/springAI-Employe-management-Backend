package com.nexahr.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DepartmentStats {
    private String department;
    private Long employeeCount;
    private Double averageSalary;
    private Double maxSalary;
    private Double minSalary;
}

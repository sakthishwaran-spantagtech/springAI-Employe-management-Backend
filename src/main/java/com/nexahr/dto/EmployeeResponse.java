package com.nexahr.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeResponse {
    private Long id;
    private String name;
    private String department;
    private String role;
    private Double salary;
    private String aiBio;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

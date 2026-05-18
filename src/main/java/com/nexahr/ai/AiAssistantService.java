package com.nexahr.ai;

import com.nexahr.dto.ChatResponse;
import com.nexahr.entity.Employee;
import com.nexahr.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * AI Assistant Service — Database-Aware RAG Architecture
 *
 * Flow:
 * 1. Detect query intent from user message
 * 2. Fetch precise, live data from PostgreSQL based on intent
 * 3. Inject real data as context into Ollama prompt
 * 4. Let Ollama synthesize a natural language response
 * 5. Return structured ChatResponse with metadata
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AiAssistantService {

    private final ChatClient chatClient;
    private final EmployeeRepository employeeRepository;
    private final DatabaseContextService contextService;

    private static final String SYSTEM_PROMPT = """
            You are NexaHR Assistant, an intelligent HR analytics assistant.
            You have DIRECT ACCESS to the company's live employee database.
            
            CRITICAL RULES:
            1. ONLY answer based on the DATABASE CONTEXT provided below. Do NOT use your training data for facts.
            2. If the database context shows no relevant data, say exactly: "No related data found in database."
            3. Be precise with numbers — always use exact figures from the database context.
            4. Keep answers concise, professional, and helpful.
            5. Never make up employee names, salaries, or any statistics not in the context.
            6. Format lists neatly when showing multiple employees.
            7. Always refer to data as "current" or "in the system" to reinforce it's live data.
            """;

    /**
     * Main entry point: process a natural language HR query using RAG.
     */
    @Transactional(readOnly = true)
    public ChatResponse processQuery(String userMessage) {
        log.info("AI query received: '{}'", userMessage);

        // Step 1: detect intent
        DatabaseContextService.QueryType queryType = contextService.detectQueryType(userMessage);
        log.debug("Detected query type: {}", queryType);

        // Step 2: fetch targeted DB data
        String dbContext = fetchTargetedContext(userMessage, queryType);
        log.debug("DB context built ({} chars)", dbContext.length());

        // Step 3: check if we have any data
        if (employeeRepository.count() == 0) {
            return ChatResponse.builder()
                    .answer("No related data found in database. The employee database is currently empty.")
                    .queryType(queryType.name())
                    .dataFound(false)
                    .source("PostgreSQL - nexahroledb")
                    .build();
        }

        // Step 4: build the prompt with injected DB context
        String fullPrompt = buildPrompt(userMessage, dbContext);
        log.debug("Sending prompt to Ollama (length: {})", fullPrompt.length());

        // Step 5: call Ollama
        String answer;
        try {
            answer = chatClient.prompt()
                    .system(SYSTEM_PROMPT)
                    .user(fullPrompt)
                    .call()
                    .content();
            log.info("Ollama response received ({} chars)", answer != null ? answer.length() : 0);
        } catch (Exception e) {
            log.error("Ollama call failed: {}", e.getMessage());
            return ChatResponse.builder()
                    .answer("AI service is currently unavailable. Please ensure Ollama is running with the llama3.2 model.")
                    .queryType(queryType.name())
                    .dataFound(true)
                    .source("ERROR")
                    .build();
        }

        return ChatResponse.builder()
                .answer(answer)
                .queryType(queryType.name())
                .dataFound(true)
                .source("PostgreSQL - nexahrdb (live)")
                .build();
    }

    /**
     * Generate AI bio for a new/updated employee.-------------------------<
     */
    public String generateEmployeeBio(String name, String role, String department) {
        try {
            String prompt = String.format("""
                    Write a concise 2-sentence professional bio for an employee profile card.
                    Name: %s | Role: %s | Department: %s
                    Be professional, warm, and encouraging. No markdown. No bullet points.
                    """, name, role != null ? role : "General", department);

            String bio = chatClient.prompt().user(prompt).call().content();
            log.info("Generated AI bio for employee: {}", name);
            return bio;
        } catch (Exception e) {
            log.warn("AI bio generation failed for {}: {}", name, e.getMessage());
            return String.format("%s is a valued member of the %s team.", name, department);
        }
    }

    /**
     * Answer a question about a specific employee.
     */
    @Transactional(readOnly = true)
    public String askAboutEmployee(Long employeeId, String question) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new RuntimeException("Employee not found with id: " + employeeId));

        String employeeContext = String.format("""
                EMPLOYEE DATA (from PostgreSQL database):
                - Name: %s
                - Department: %s
                - Role: %s
                - Salary: $%.2f/year
                - Bio: %s
                - In system since: %s
                """,
                employee.getName(),
                employee.getDepartment(),
                employee.getRole() != null ? employee.getRole() : "N/A",
                employee.getSalary(),
                employee.getAiBio() != null ? employee.getAiBio() : "N/A",
                employee.getCreatedAt() != null ? employee.getCreatedAt().toString() : "N/A"
        );

        String prompt = String.format("""
                %s
                
                HR QUESTION: %s
                
                Answer based ONLY on the employee data above. Be professional and concise (2-3 sentences).
                """, employeeContext, question);

        return chatClient.prompt().user(prompt).call().content();
    }

    // ── Private Helpers ──────────────────────────────────────────────────────

    private String fetchTargetedContext(String message, DatabaseContextService.QueryType queryType) {
        String lower = message.toLowerCase();

        return switch (queryType) {
            case COUNT -> {
                long total = employeeRepository.count();
                // Check if asking about specific department
                for (String dept : employeeRepository.findAllDepartments()) {
                    if (lower.contains(dept.toLowerCase())) {
                        long deptCount = employeeRepository.countByDepartmentIgnoreCase(dept);
                        yield String.format("Total employees in %s department: %d\nTotal employees overall: %d",
                                dept, deptCount, total);
                    }
                }
                yield String.format("Total employee count in database: %d", total);
            }

            case AVERAGE_SALARY -> {
                Double avg = employeeRepository.findAverageSalary();
                yield String.format("Average salary across all employees: $%.2f", avg != null ? avg : 0);
            }

            case HIGHEST_SALARY -> {
                Optional<Employee> top = employeeRepository.findTopBySalary();
                yield top.map(e -> String.format(
                        "Highest paid employee:\n- Name: %s\n- Department: %s\n- Role: %s\n- Salary: $%.2f",
                        e.getName(), e.getDepartment(), e.getRole(), e.getSalary()))
                        .orElse("No employee data available.");
            }

            case LOWEST_SALARY -> {
                Optional<Employee> bottom = employeeRepository.findBottomBySalary();
                yield bottom.map(e -> String.format(
                        "Lowest paid employee:\n- Name: %s\n- Department: %s\n- Role: %s\n- Salary: $%.2f",
                        e.getName(), e.getDepartment(), e.getRole(), e.getSalary()))
                        .orElse("No employee data available.");
            }

            case DEPARTMENT -> {
                // Check if a specific department is mentioned
                for (String dept : employeeRepository.findAllDepartments()) {
                    if (lower.contains(dept.toLowerCase())) {
                        yield contextService.buildDepartmentContext(dept);
                    }
                }
                // General department overview
                List<Object[]> stats = employeeRepository.findDepartmentStats();
                StringBuilder sb = new StringBuilder("DEPARTMENTS IN DATABASE:\n");
                for (Object[] row : stats) {
                    sb.append(String.format("- %s: %d employees, avg salary: $%.0f\n",
                            row[0], row[1], row[2] != null ? (Double) row[2] : 0));
                }
                yield sb.toString();
            }

            case LATEST -> {
                Optional<Employee> latest = employeeRepository.findLatestEmployee();
                yield latest.map(e -> String.format(
                        "Most recently added employee:\n- Name: %s\n- Department: %s\n- Role: %s\n- Joined: %s",
                        e.getName(), e.getDepartment(), e.getRole(),
                        e.getCreatedAt() != null ? e.getCreatedAt().toString() : "N/A"))
                        .orElse("No employee data available.");
            }

            case THIS_MONTH -> {
                LocalDateTime startOfMonth = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0);
                List<Employee> thisMonth = employeeRepository.findEmployeesJoinedSince(startOfMonth);
                if (thisMonth.isEmpty()) {
                    yield "No employees joined this month.";
                }
                StringBuilder sb = new StringBuilder(String.format("Employees who joined this month (%d total):\n", thisMonth.size()));
                thisMonth.forEach(e -> sb.append(String.format("- %s (%s)\n", e.getName(), e.getDepartment())));
                yield sb.toString();
            }

            case SALARY -> {
                Double avg = employeeRepository.findAverageSalary();
                Double max = employeeRepository.findMaxSalary();
                Double min = employeeRepository.findMinSalary();
                Double total = employeeRepository.findTotalSalary();
                yield String.format("SALARY STATISTICS:\n- Average: $%.2f\n- Highest: $%.2f\n- Lowest: $%.2f\n- Total Payroll: $%.2f",
                        avg != null ? avg : 0, max != null ? max : 0,
                        min != null ? min : 0, total != null ? total : 0);
            }

            default -> contextService.buildFullContext();
        };
    }

    private String buildPrompt(String userMessage, String dbContext) {
        return String.format("""
                DATABASE CONTEXT (live data from PostgreSQL):
                ---
                %s
                ---
                
                USER QUESTION: %s
                
                Instructions:
                - Answer ONLY using facts from the DATABASE CONTEXT above
                - Be accurate, concise, and professional
                - If the answer is not in the database context, say "No related data found in database."
                - Use exact numbers and names from the context
                """, dbContext, userMessage);
    }
}

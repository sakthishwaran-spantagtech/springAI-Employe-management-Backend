package com.nexahr.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatResponse {
    private String answer;
    private String queryType;
    private boolean dataFound;
    private String source;
}

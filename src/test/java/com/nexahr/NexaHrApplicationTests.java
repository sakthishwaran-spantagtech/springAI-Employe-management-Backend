package com.nexahr;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.ai.ollama.chat.model=tinyllama",
    "spring.ai.ollama.base-url=http://localhost:11434"
})
class NexaHrApplicationTests {

    @Test
    void contextLoads() {
        // Smoke test: verifies Spring context loads without errors
    }
}

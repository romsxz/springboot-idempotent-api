package com.example.idempotent;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class IdempotentApiApplicationTests {

    @Test
    void contextLoads() {
        // Verifies that the entire Spring application context starts without errors
    }
}

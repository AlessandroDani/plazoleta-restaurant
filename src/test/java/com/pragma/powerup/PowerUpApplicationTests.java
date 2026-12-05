package com.pragma.powerup;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "jwt.secret=test-secret")
class PowerUpApplicationTests {

    @Test
    void contextLoads() {
    }

}

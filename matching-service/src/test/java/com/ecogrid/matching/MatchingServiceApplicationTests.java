package com.ecogrid.matching;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = "eureka.client.enabled=false")
class MatchingServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}

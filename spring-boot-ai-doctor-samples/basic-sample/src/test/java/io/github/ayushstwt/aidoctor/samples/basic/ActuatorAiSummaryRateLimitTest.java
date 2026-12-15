package io.github.ayushstwt.aidoctor.samples.basic;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** A cache that expires at once, and a minimum interval that does not: the second call is limited. */
@SpringBootTest(properties = {
        "spring.main.web-application-type=servlet",
        "management.endpoints.web.exposure.include=aidoctor",
        "ai-doctor.ai.enabled=true",
        "ai-doctor.ai.api-key=gsk_TESTKEY123",
        "ai-doctor.actuator.ai-summary.enabled=true",
        "ai-doctor.actuator.ai-summary.cache-ttl=1ms",
        "ai-doctor.actuator.ai-summary.min-interval=1h" })
@AutoConfigureMockMvc
class ActuatorAiSummaryRateLimitTest {

    private static final StubProvider PROVIDER = new StubProvider();

    @DynamicPropertySource
    static void provider(DynamicPropertyRegistry registry) {
        registry.add("ai-doctor.ai.base-url", PROVIDER::baseUrl);
    }

    @AfterAll
    static void stopProvider() {
        PROVIDER.close();
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void secondCallAnswersHttp429() throws Exception {
        mockMvc.perform(post("/actuator/aidoctor")).andExpect(status().isOk());
        Thread.sleep(50);

        mockMvc.perform(post("/actuator/aidoctor"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value("RATE_LIMITED"))
                .andExpect(jsonPath("$.retryAfterSeconds").isNumber());
    }
}

package io.github.ayushstwt.aidoctor.samples.basic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

/**
 * Both flags are on here, and the provider is a stub on the loopback interface. The sample's
 * defaults are not changed: without these properties there is no POST summary.
 */
@SpringBootTest(properties = {
        "spring.main.web-application-type=servlet",
        "management.endpoints.web.exposure.include=aidoctor",
        "ai-doctor.ai.enabled=true",
        "ai-doctor.ai.api-key=gsk_TESTKEY123",
        "ai-doctor.actuator.ai-summary.enabled=true",
        "ai-doctor.actuator.ai-summary.min-interval=0s" })
@AutoConfigureMockMvc
class ActuatorAiSummaryTest {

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
    void postReturnsASummaryAndTheSecondCallIsCached() throws Exception {
        mockMvc.perform(post("/actuator/aidoctor"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OK"))
                .andExpect(jsonPath("$.text").value(StubProvider.ANSWER))
                .andExpect(jsonPath("$.cached").value(false))
                .andExpect(jsonPath("$.generatedAt").isNotEmpty());
        mockMvc.perform(post("/actuator/aidoctor"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OK"))
                .andExpect(jsonPath("$.cached").value(true));

        assertThat(PROVIDER.requests()).hasSize(1);
        assertThat(PROVIDER.requests().get(0)).contains("diagnostics-data").doesNotContain("gsk_TESTKEY123");
    }

    @Test
    void getStaysDeterministicAndShowsNoAiText() throws Exception {
        int before = PROVIDER.requests().size();

        String body = mockMvc.perform(get("/actuator/aidoctor"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settings['ai-doctor.ai.provider']").value("groq"))
                .andExpect(jsonPath("$.settings['ai-doctor.ai.api-key']").value("configured: true"))
                .andReturn().getResponse().getContentAsString();

        assertThat(PROVIDER.requests()).hasSize(before);
        assertThat(body).doesNotContain(StubProvider.ANSWER, "gsk_TESTKEY123", "127.0.0.1");
    }
}

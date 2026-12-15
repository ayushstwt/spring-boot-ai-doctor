package io.github.ayushstwt.aidoctor.samples.basic;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/** AI is configured, but the summary flag is not set: the POST only says it is off. */
@SpringBootTest(properties = {
        "spring.main.web-application-type=servlet",
        "management.endpoints.web.exposure.include=aidoctor",
        "ai-doctor.ai.enabled=true",
        "ai-doctor.ai.api-key=gsk_TESTKEY123" })
@AutoConfigureMockMvc
class ActuatorAiSummaryDisabledTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void postIsDisabledByDefault() throws Exception {
        mockMvc.perform(post("/actuator/aidoctor"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISABLED"))
                .andExpect(jsonPath("$.text").doesNotExist());
    }
}

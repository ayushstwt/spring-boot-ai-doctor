package io.github.ayushstwt.aidoctor.samples.basic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The endpoint is switched on here, with a web application, which the sample is not by default.
 */
@SpringBootTest(properties = {
        "spring.main.web-application-type=servlet",
        "management.endpoints.web.exposure.include=aidoctor",
        "ai-doctor.ai.api-key=gsk_TESTKEY123" })
@AutoConfigureMockMvc
class ActuatorEndpointTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void showsDiagnosticsWithoutTheApiKey() throws Exception {
        String body = mockMvc.perform(get("/actuator/aidoctor"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.libraryVersion").isNotEmpty())
                .andExpect(jsonPath("$.settings['ai-doctor.ai.api-key']").value("configured: true"))
                .andExpect(jsonPath("$.conditions.positiveMatches").isNumber())
                .andExpect(jsonPath("$.beans.totalBeans").isNumber())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("gsk_TESTKEY123");
    }
}

package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ayushstwt.aidoctor.core.FailureReportFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Calls the real Groq API with a made-up failure. Opt-in: it is skipped unless
 * {@code AI_DOCTOR_LIVE_TESTS} is {@code true} and {@code GROQ_API_KEY} is set.
 */
@EnabledIfEnvironmentVariable(named = "AI_DOCTOR_LIVE_TESTS", matches = "true")
@EnabledIfEnvironmentVariable(named = "GROQ_API_KEY", matches = ".+")
class GroqIntegrationTest {

    @Test
    void explainsAFailure() {
        AiSettings settings = new AiSettings(true, null, System.getenv("GROQ_API_KEY"), null, null);

        assertThat(new OpenAiCompatibleAiExplainer(settings)
                .explain(new FailureReportFactory().create(new IllegalStateException("Port 8080 is already in use"))))
                .hasValueSatisfying(answer -> assertThat(answer).isNotBlank());
    }
}

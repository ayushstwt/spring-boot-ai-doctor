package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class AiExplainersTest {

    private final AiSettings settings = new AiSettings(true, null, "key", null, null);

    @Test
    void createsExplainerWhenSpringAiIsPresent() {
        assertThat(AiExplainers.create(settings)).containsInstanceOf(OpenAiCompatibleAiExplainer.class);
    }

    @Test
    void createsNothingWithoutSpringAi(CapturedOutput output) throws IOException {
        try (FilteredClassLoader classLoader = new FilteredClassLoader("org.springframework.ai")) {
            assertThat(AiExplainers.create(settings, classLoader)).isEmpty();
        }
        assertThat(output).contains("add the dependency org.springframework.ai:spring-ai-openai");
    }
}

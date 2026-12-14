package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.mock.env.MockEnvironment;

/** From the failure to the prompt, without a provider. */
@ExtendWith(OutputCaptureExtension.class)
class AiDoctorEndToEndTest {

    @Test
    void sendsMaskedAndLimitedPrompt(CapturedOutput output) {
        List<String> prompts = new ArrayList<>();
        MockEnvironment environment = new MockEnvironment()
                .withProperty("ai-doctor.ai.enabled", "true")
                .withProperty("ai-doctor.ai.api-key", "key")
                .withProperty("ai-doctor.ai.max-stack-lines", "4")
                .withProperty("ai-doctor.masking.patterns", "CUST-\\d{3,8}");
        AiDoctorFailureAnalyzer analyzer = new AiDoctorFailureAnalyzer(environment,
                settings -> Optional.of(report -> {
                    prompts.add(OpenAiCompatibleAiExplainer.createPromptBuilder(settings).build(report));
                    return Optional.of("Fix it.");
                }));
        Throwable rootCause = new IllegalArgumentException("Failed to convert for value [hidden-port] "
                + "password=hidden-password of bob@example.com at 10.1.2.3 for CUST-12345");
        StackTraceElement[] frames = new StackTraceElement[20];
        for (int i = 0; i < frames.length; i++) {
            frames[i] = new StackTraceElement("example.Type", "method" + i, "Type.java", i + 1);
        }
        rootCause.setStackTrace(frames);

        assertThat(analyzer.analyze(new IllegalStateException("startup failed", rootCause))).isNull();

        assertThat(prompts).singleElement().asString()
                .contains("<failure-data>", "</failure-data>")
                .contains("for value [****] password=**** of ****@**** at **** for ****")
                .contains("method1(", "... 18 more lines")
                .doesNotContain("hidden-port", "hidden-password", "bob@", "10.1.2.3", "CUST-12345", "method2(");
        // The local report is not masked and keeps its own limit
        assertThat(output).contains("Fix it.", "hidden-port", "method19(");
    }

    /** A real failing startup, because Spring Boot changes the logging before it analyses it. */
    @Test
    void showsConfigurationWarningsWhenStartupFails(CapturedOutput output) {
        SpringApplication application = new SpringApplication(FailingStartup.class);
        application.setWebApplicationType(WebApplicationType.NONE);

        // Port 1 on the loopback interface, where nothing answers
        assertThatThrownBy(() -> application.run(
                "--ai-doctor.ai.enabled=true",
                "--ai-doctor.ai.api-key=key",
                "--ai-doctor.ai.base-url=http://127.0.0.1:1",
                "--ai-doctor.masking.patterns=(unclosed",
                "--ai-doctor.ai.prompt-template={nope} {message}"))
                .isInstanceOf(BeanCreationException.class);

        assertThat(output)
                .contains("AI Doctor: startup failure report")
                .containsOnlyOnce("skipped invalid masking pattern '(unclosed'")
                .containsOnlyOnce("unknown placeholders in the prompt template are left as they are: {nope}");
    }

    static class FailingStartup {

        @Bean
        Object broken() {
            throw new IllegalStateException("broken on purpose");
        }
    }
}

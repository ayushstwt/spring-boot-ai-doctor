package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.env.MockEnvironment;

@ExtendWith(OutputCaptureExtension.class)
class StackTraceLimitsTest {

    @Test
    void usesDefaults(CapturedOutput output) {
        assertThat(StackTraceLimits.report(new MockEnvironment())).isEqualTo(30);
        assertThat(StackTraceLimits.ai(new MockEnvironment())).isEqualTo(10);
        assertThat(StackTraceLimits.report(null)).isEqualTo(30);
        assertThat(StackTraceLimits.ai(null)).isEqualTo(10);
        assertThat(output).doesNotContain("must be a number");
    }

    @Test
    void readsConfiguredValues() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("ai-doctor.max-stack-lines", " 50 ")
                .withProperty("ai-doctor.ai.max-stack-lines", "${AI_LINES}")
                .withProperty("AI_LINES", "2");

        assertThat(StackTraceLimits.report(environment)).isEqualTo(50);
        assertThat(StackTraceLimits.ai(environment)).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "0", "1", "many", "1.5", "99999999999", "${NOT_DEFINED_ANYWHERE}"})
    void fallsBackWithOneWarningForInvalidValues(String value, CapturedOutput output) {
        MockEnvironment environment = new MockEnvironment().withProperty("ai-doctor.ai.max-stack-lines", value);

        assertThat(StackTraceLimits.ai(environment)).isEqualTo(10);
        assertThat(output).containsOnlyOnce("ai-doctor.ai.max-stack-lines must be a number of at least 2, using 10");
    }
}

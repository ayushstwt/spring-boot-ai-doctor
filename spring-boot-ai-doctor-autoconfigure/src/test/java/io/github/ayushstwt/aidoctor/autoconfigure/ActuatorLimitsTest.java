package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.env.MockEnvironment;

@ExtendWith(OutputCaptureExtension.class)
class ActuatorLimitsTest {

    @Test
    void defaultsToTwentyWithoutAWarning(CapturedOutput output) {
        assertThat(ActuatorLimits.maxConditions(new MockEnvironment())).isEqualTo(20);
        assertThat(ActuatorLimits.maxConditions(null)).isEqualTo(20);
        assertThat(output).doesNotContain("must be a number");
    }

    @Test
    void readsAValidValue() {
        MockEnvironment environment = new MockEnvironment().withProperty("ai-doctor.actuator.max-conditions", " 5 ");

        assertThat(ActuatorLimits.maxConditions(environment)).isEqualTo(5);
    }

    @Test
    void invalidValuesGiveTheDefaultAndOneWarning(CapturedOutput output) {
        for (String value : new String[] {"abc", "0", "-3", "2.5"}) {
            MockEnvironment environment = new MockEnvironment().withProperty("ai-doctor.actuator.max-conditions", value);

            assertThat(ActuatorLimits.maxConditions(environment)).isEqualTo(20);
        }
        assertThat(output.getAll().split("ai-doctor.actuator.max-conditions must be a number", -1)).hasSize(5);
    }
}

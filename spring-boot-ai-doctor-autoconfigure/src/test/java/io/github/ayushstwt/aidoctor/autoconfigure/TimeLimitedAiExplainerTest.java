package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ayushstwt.aidoctor.core.AiExplainer;
import io.github.ayushstwt.aidoctor.core.FailureReport;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class TimeLimitedAiExplainerTest {

    private final FailureReport report = new FailureReport("A", "B", "message", List.of(), "trace");

    @Test
    void returnsAnswer() {
        assertThat(explain(ignored -> Optional.of("answer"))).contains("answer");
    }

    @Test
    void warnsAboutEmptyAnswer(CapturedOutput output) {
        assertThat(explain(ignored -> Optional.of("  "))).isEmpty();
        assertThat(output).containsOnlyOnce("no AI explanation, the answer was empty");
    }

    @Test
    void warnsWithoutExceptionMessage(CapturedOutput output) {
        AiExplainer failing = ignored -> {
            throw new IllegalStateException("do-not-log");
        };

        assertThat(explain(failing)).isEmpty();
        assertThat(output)
                .containsOnlyOnce("no AI explanation, the call failed with IllegalStateException")
                .doesNotContain("do-not-log");
    }

    @Test
    void survivesErrors(CapturedOutput output) {
        AiExplainer failing = ignored -> {
            throw new NoClassDefFoundError("missing/Type");
        };

        assertThat(explain(failing)).isEmpty();
        assertThat(output).contains("the call failed with NoClassDefFoundError");
    }

    @Test
    void givesUpAfterTimeoutAndInterruptsTheCall(CapturedOutput output) throws InterruptedException {
        CountDownLatch interrupted = new CountDownLatch(1);
        AiExplainer slow = ignored -> {
            try {
                Thread.sleep(60_000);
            }
            catch (InterruptedException ex) {
                interrupted.countDown();
            }
            return Optional.of("too late");
        };

        Optional<String> answer = new TimeLimitedAiExplainer(slow, Duration.ofMillis(100)).explain(report);

        assertThat(answer).isEmpty();
        assertThat(interrupted.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(output).containsOnlyOnce("no AI explanation, no answer within 100 ms");
    }

    private Optional<String> explain(AiExplainer delegate) {
        return new TimeLimitedAiExplainer(delegate, Duration.ofSeconds(10)).explain(report);
    }
}

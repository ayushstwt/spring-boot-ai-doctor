package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ayushstwt.aidoctor.core.AiExplainer;
import io.github.ayushstwt.aidoctor.core.FailureReport;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.diagnostics.FailureAnalyzer;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.env.Environment;
import org.springframework.core.io.support.SpringFactoriesLoader;
import org.springframework.core.io.support.SpringFactoriesLoader.ArgumentResolver;
import org.springframework.mock.env.MockEnvironment;

@ExtendWith(OutputCaptureExtension.class)
class AiDoctorFailureAnalyzerTest {

    private static final String HEADER = "AI Doctor: startup failure report";

    private final Throwable failure = new IllegalStateException("outer", new IllegalArgumentException("inner"));

    @Test
    void logsReportAndReturnsNull(CapturedOutput output) {
        AiDoctorFailureAnalyzer analyzer = new AiDoctorFailureAnalyzer(new MockEnvironment());

        assertThat(analyzer.analyze(failure)).isNull();
        assertThat(output).contains(HEADER).contains("Root cause : java.lang.IllegalArgumentException");
    }

    @Test
    void doesNothingWhenDisabled(CapturedOutput output) {
        MockEnvironment environment = new MockEnvironment().withProperty("ai-doctor.enabled", "false");

        assertThat(new AiDoctorFailureAnalyzer(environment).analyze(failure)).isNull();
        assertThat(output).doesNotContain(HEADER);
    }

    @Test
    void reportsWhenThereIsNoEnvironment(CapturedOutput output) {
        assertThat(new AiDoctorFailureAnalyzer(null).analyze(failure)).isNull();
        assertThat(output).contains(HEADER);
    }

    @Test
    void neverThrows() {
        MockEnvironment invalidValue = new MockEnvironment().withProperty("ai-doctor.enabled", "not-a-boolean");
        Throwable brokenFailure = new RuntimeException() {
            @Override
            public synchronized Throwable getCause() {
                throw new StackOverflowError();
            }
        };

        assertThat(new AiDoctorFailureAnalyzer(invalidValue).analyze(failure)).isNull();
        assertThat(new AiDoctorFailureAnalyzer(null).analyze(brokenFailure, brokenFailure)).isNull();
    }

    @Test
    void appendsAiExplanation(CapturedOutput output) {
        assertThat(analyzer(aiEnabled(), report -> Optional.of("Try this fix.")).analyze(failure)).isNull();
        assertThat(output).contains(HEADER).contains("AI explanation").contains("Try this fix.");
    }

    @Test
    void logsReportWhenExplanationIsEmpty(CapturedOutput output) {
        assertThat(analyzer(aiEnabled(), report -> Optional.empty()).analyze(failure)).isNull();
        assertThat(output).contains(HEADER).doesNotContain("AI explanation (");
    }

    @Test
    void logsReportWhenExplainerThrows(CapturedOutput output) {
        AiExplainer failing = report -> {
            throw new IllegalStateException("boom");
        };

        assertThat(analyzer(aiEnabled(), failing).analyze(failure)).isNull();
        assertThat(output).contains(HEADER).containsOnlyOnce("no AI explanation").doesNotContain("boom");
    }

    @Test
    void logsReportWhenExplainerIsTooSlow(CapturedOutput output) {
        AiExplainer slow = report -> {
            try {
                Thread.sleep(60_000);
            }
            catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            return Optional.of("too late");
        };
        MockEnvironment environment = aiEnabled().withProperty("ai-doctor.ai.timeout", "100ms");

        assertThat(analyzer(environment, slow).analyze(failure)).isNull();
        assertThat(output).contains(HEADER).contains("no answer within 100 ms").doesNotContain("too late");
    }

    @Test
    void doesNotUseAiByDefault(CapturedOutput output) {
        List<AiSettings> requested = new ArrayList<>();
        MockEnvironment environment = new MockEnvironment().withProperty("ai-doctor.ai.api-key", "key");

        recording(environment, requested).analyze(failure);
        recording(null, requested).analyze(failure);

        assertThat(requested).isEmpty();
        assertThat(output).contains(HEADER).doesNotContain("no AI explanation");
    }

    @Test
    void warnsOnceWhenApiKeyIsMissing(CapturedOutput output) {
        List<AiSettings> requested = new ArrayList<>();
        MockEnvironment environment = new MockEnvironment()
                .withProperty("ai-doctor.ai.enabled", "true")
                .withProperty("ai-doctor.ai.api-key", " ");

        recording(environment, requested).analyze(failure);

        assertThat(requested).isEmpty();
        assertThat(output).contains(HEADER).containsOnlyOnce("ai-doctor.ai.api-key is not set");
    }

    @Test
    void logsReportWhenAiSettingIsInvalid(CapturedOutput output) {
        MockEnvironment environment = aiEnabled().withProperty("ai-doctor.ai.timeout", "soon");

        assertThat(analyzer(environment, report -> Optional.of("unused")).analyze(failure)).isNull();
        assertThat(output).contains(HEADER).containsOnlyOnce("no AI explanation");
    }

    @Test
    void sendsShorterStackTraceToExplainerThanItLogs(CapturedOutput output) {
        List<FailureReport> sent = new ArrayList<>();

        analyzer(aiEnabled(), capturing(sent)).analyze(withFrames(100));

        assertThat(sent).singleElement()
                .satisfies(report -> assertThat(report.trimmedStackTrace().lines()).hasSize(10));
        assertThat(output).contains("... 72 more lines");
    }

    @Test
    void appliesConfiguredStackLineLimits(CapturedOutput output) {
        List<FailureReport> sent = new ArrayList<>();
        MockEnvironment environment = aiEnabled()
                .withProperty("ai-doctor.max-stack-lines", "5")
                .withProperty("ai-doctor.ai.max-stack-lines", "3");

        analyzer(environment, capturing(sent)).analyze(withFrames(100));

        assertThat(sent).singleElement()
                .satisfies(report -> assertThat(report.trimmedStackTrace().lines()).hasSize(3));
        assertThat(output).contains("... 97 more lines").doesNotContain("method4(");
    }

    @Test
    void fallsBackToDefaultStackLineLimits(CapturedOutput output) {
        List<FailureReport> sent = new ArrayList<>();
        MockEnvironment environment = aiEnabled()
                .withProperty("ai-doctor.max-stack-lines", "-5")
                .withProperty("ai-doctor.ai.max-stack-lines", "lots");

        assertThat(analyzer(environment, capturing(sent)).analyze(withFrames(100))).isNull();

        assertThat(sent).singleElement()
                .satisfies(report -> assertThat(report.trimmedStackTrace().lines()).hasSize(10));
        assertThat(output)
                .contains(HEADER, "... 72 more lines")
                .containsOnlyOnce("ai-doctor.max-stack-lines must be")
                .containsOnlyOnce("ai-doctor.ai.max-stack-lines must be");
    }

    @Test
    void isRegisteredInSpringFactories() {
        ArgumentResolver resolver = ArgumentResolver.of(Environment.class, new MockEnvironment());

        assertThat(load(resolver)).hasAtLeastOneElementOfType(AiDoctorFailureAnalyzer.class);
    }

    @Test
    void canBeCreatedWithoutApplicationContext() {
        assertThat(load(null)).hasAtLeastOneElementOfType(AiDoctorFailureAnalyzer.class);
    }

    private static MockEnvironment aiEnabled() {
        return new MockEnvironment()
                .withProperty("ai-doctor.ai.enabled", "true")
                .withProperty("ai-doctor.ai.api-key", "key");
    }

    private static AiDoctorFailureAnalyzer analyzer(Environment environment, AiExplainer explainer) {
        return new AiDoctorFailureAnalyzer(environment, settings -> Optional.of(explainer));
    }

    private static AiDoctorFailureAnalyzer recording(Environment environment, List<AiSettings> requested) {
        return new AiDoctorFailureAnalyzer(environment, settings -> {
            requested.add(settings);
            return Optional.empty();
        });
    }

    private static AiExplainer capturing(List<FailureReport> sent) {
        return report -> {
            sent.add(report);
            return Optional.of("answer");
        };
    }

    private static Throwable withFrames(int count) {
        StackTraceElement[] frames = new StackTraceElement[count];
        for (int i = 0; i < count; i++) {
            frames[i] = new StackTraceElement("example.Type", "method" + i, "Type.java", i + 1);
        }
        Throwable throwable = new IllegalStateException("boom");
        throwable.setStackTrace(frames);
        return throwable;
    }

    private List<FailureAnalyzer> load(ArgumentResolver resolver) {
        return SpringFactoriesLoader.forDefaultResourceLocation(getClass().getClassLoader())
                .load(FailureAnalyzer.class, resolver,
                        (factoryType, factoryImplementationName, ex) -> {
                            // Other analyzers on the classpath may need arguments we do not supply
                        });
    }
}

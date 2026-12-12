package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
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
    void respectsEnvironmentSetThroughAwareCallback(CapturedOutput output) {
        AiDoctorFailureAnalyzer analyzer = new AiDoctorFailureAnalyzer(null);
        analyzer.setEnvironment(new MockEnvironment().withProperty("ai-doctor.enabled", "false"));

        analyzer.analyze(failure);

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
    void isRegisteredInSpringFactories() {
        ArgumentResolver resolver = ArgumentResolver.of(Environment.class, new MockEnvironment());

        assertThat(load(resolver)).hasAtLeastOneElementOfType(AiDoctorFailureAnalyzer.class);
    }

    @Test
    void canBeCreatedWithoutApplicationContext() {
        assertThat(load(null)).hasAtLeastOneElementOfType(AiDoctorFailureAnalyzer.class);
    }

    private List<FailureAnalyzer> load(ArgumentResolver resolver) {
        return SpringFactoriesLoader.forDefaultResourceLocation(getClass().getClassLoader())
                .load(FailureAnalyzer.class, resolver,
                        (factoryType, factoryImplementationName, ex) -> {
                            // Other analyzers on the classpath may need arguments we do not supply
                        });
    }
}

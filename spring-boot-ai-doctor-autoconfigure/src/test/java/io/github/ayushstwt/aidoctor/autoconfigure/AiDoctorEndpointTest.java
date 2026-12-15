package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.ayushstwt.aidoctor.core.DiagnosticsReport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.condition.ConditionEvaluationReport;
import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.support.GenericApplicationContext;

class AiDoctorEndpointTest {

    private static final String FAKE_KEY = "gsk_TESTKEY123";

    private final ObjectMapper json = new ObjectMapper();

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AiDoctorEndpointAutoConfiguration.class))
            .withPropertyValues("management.endpoints.web.exposure.include=aidoctor");

    private static void record(ConfigurableApplicationContext context, String source, boolean match, String message) {
        ConditionEvaluationReport.get(context.getBeanFactory()).recordConditionEvaluation(source,
                (conditionContext, metadata) -> match,
                match ? ConditionOutcome.match(message) : ConditionOutcome.noMatch(message));
    }

    @Test
    void reportsVersionSettingsConditionsAndBeans() {
        runner.withInitializer(context -> {
            record(context, "com.example.GoodAutoConfiguration", true, "matched");
            record(context, "com.example.MissingAutoConfiguration", false, "did not find class 'x.Y'");
        }).run(context -> {
            DiagnosticsReport report = context.getBean(AiDoctorEndpoint.class).diagnostics();

            assertThat(report.errors()).isEmpty();
            assertThat(report.libraryVersion()).isNotBlank();
            assertThat(report.settings()).containsEntry("ai-doctor.enabled", "true")
                    .containsEntry("ai-doctor.ai.enabled", "false")
                    .containsEntry("ai-doctor.actuator.max-conditions", "20");
            assertThat(report.conditions().positiveMatches()).isGreaterThanOrEqualTo(1);
            assertThat(report.conditions().negativeMatchSamples()).anySatisfy(match -> {
                assertThat(match.autoConfiguration()).isEqualTo("com.example.MissingAutoConfiguration");
                assertThat(match.reason()).isEqualTo("did not find class 'x.Y'");
            });
            assertThat(report.beans().totalBeans()).isPositive();
            assertThat(report.beans().beansPerPackage()).isNotEmpty();
        });
    }

    @Test
    void negativeMatchesAreBoundedByTheProperty() {
        runner.withPropertyValues("ai-doctor.actuator.max-conditions=3").withInitializer(context -> {
            for (int i = 0; i < 30; i++) {
                record(context, "com.example.Auto" + String.format("%02d", i), false, "no");
            }
        }).run(context -> {
            DiagnosticsReport report = context.getBean(AiDoctorEndpoint.class).diagnostics();

            assertThat(report.conditions().negativeMatchSamples()).hasSize(3);
            assertThat(report.conditions().negativeMatches()).isGreaterThanOrEqualTo(30);
        });
    }

    @Test
    void defaultBoundIsTwenty() {
        runner.withInitializer(context -> {
            for (int i = 0; i < 40; i++) {
                record(context, "com.example.Auto" + i, false, "no");
            }
        }).run(context -> assertThat(context.getBean(AiDoctorEndpoint.class).diagnostics()
                .conditions().negativeMatchSamples()).hasSize(20));
    }

    @Test
    void longReasonsAreTruncated() {
        runner.withInitializer(context -> record(context, "com.example.Long", false, "r".repeat(5000)))
                .run(context -> assertThat(context.getBean(AiDoctorEndpoint.class).diagnostics()
                        .conditions().negativeMatchSamples())
                        .filteredOn(match -> match.autoConfiguration().equals("com.example.Long"))
                        .singleElement()
                        .satisfies(match -> assertThat(match.reason()).hasSize(200).endsWith("...")));
    }

    @Test
    void secretsInAReasonAreMasked() {
        runner.withInitializer(context -> record(context, "com.example.Leaky", false, "password=hunter2 was set"))
                .run(context -> assertThat(json.writeValueAsString(context.getBean(AiDoctorEndpoint.class).diagnostics()))
                        .doesNotContain("hunter2"));
    }

    @Test
    void apiKeyIsNeverShown() {
        runner.withPropertyValues("ai-doctor.ai.api-key=" + FAKE_KEY, "ai-doctor.ai.enabled=true")
                .run(context -> {
                    DiagnosticsReport report = context.getBean(AiDoctorEndpoint.class).diagnostics();
                    String text = json.writeValueAsString(report);

                    assertThat(text).doesNotContain(FAKE_KEY).doesNotContain("TESTKEY");
                    assertThat(report.settings()).containsEntry("ai-doctor.ai.api-key", "configured: true");
                });
    }

    @Test
    void apiKeyShowsAsNotConfiguredWhenMissingOrUnresolved() {
        runner.withPropertyValues("ai-doctor.ai.api-key=${DOES_NOT_EXIST_ANYWHERE}")
                .run(context -> assertThat(context.getBean(AiDoctorEndpoint.class).diagnostics().settings())
                        .containsEntry("ai-doctor.ai.api-key", "configured: false"));
    }

    @Test
    void aSecretInAShownSettingIsStillMasked() {
        runner.withPropertyValues("ai-doctor.ai.model=gsk_ABCDEFGHIJKLMNOPQRSTUV123")
                .run(context -> assertThat(json.writeValueAsString(context.getBean(AiDoctorEndpoint.class).diagnostics()))
                        .doesNotContain("ABCDEFGHIJKLMNOP").contains("****"));
    }

    @Test
    void promptTemplatesAndMaskingPatternsAreNotShown() {
        runner.withPropertyValues(
                "ai-doctor.ai.prompt-template=TOP-SECRET-PROMPT {message}",
                "ai-doctor.ai.prompt-template-location=file:/etc/very-private/prompt.txt",
                "ai-doctor.masking.patterns=CUSTOMER-PATTERN-\\\\d+").run(context -> {
                    DiagnosticsReport report = context.getBean(AiDoctorEndpoint.class).diagnostics();
                    String text = json.writeValueAsString(report);

                    assertThat(text).doesNotContain("TOP-SECRET-PROMPT").doesNotContain("very-private")
                            .doesNotContain("CUSTOMER-PATTERN");
                    assertThat(report.settings()).containsEntry("ai-doctor.ai.prompt-template", "configured: true")
                            .containsEntry("ai-doctor.masking.patterns", "configured: true");
                });
    }

    @Test
    void baseUrlIsNotShown() {
        runner.withPropertyValues("ai-doctor.ai.base-url=https://user:pw-in-url@example.invalid/openai")
                .run(context -> assertThat(json.writeValueAsString(context.getBean(AiDoctorEndpoint.class).diagnostics()))
                        .doesNotContain("pw-in-url").doesNotContain("example.invalid"));
    }

    @Test
    void doesNotThrowWhenTheConditionReportIsMissing() {
        try (GenericApplicationContext context = new GenericApplicationContext()) {
            context.refresh();

            DiagnosticsReport report = new AiDoctorEndpoint(context, 20).diagnostics();

            assertThat(report.conditions().positiveMatches()).isZero();
            assertThat(report.conditions().negativeMatchSamples()).isEmpty();
            assertThat(report.errors()).singleElement().asString().startsWith("conditions: unavailable");
            // The other sections are still there
            assertThat(report.settings()).isNotEmpty();
            assertThat(report.beans()).isNotNull();
        }
    }

    @Test
    void doesNotThrowWhenEverythingFails() {
        ApplicationContext context = mock(ApplicationContext.class);
        when(context.getEnvironment()).thenThrow(new IllegalStateException("password=hunter2"));
        when(context.getBeanProvider(ConditionEvaluationReport.class)).thenThrow(new IllegalStateException("boom"));
        when(context.getBeanDefinitionNames()).thenThrow(new IllegalStateException("boom"));

        DiagnosticsReport report = new AiDoctorEndpoint(context, 20).diagnostics();

        assertThat(report.settings()).isEmpty();
        assertThat(report.conditions().negativeMatches()).isZero();
        assertThat(report.beans().totalBeans()).isZero();
        assertThat(report.errors()).hasSize(3).allSatisfy(error -> assertThat(error).doesNotContain("hunter2"));
    }

    @Test
    void doesNotThrowWhenTheEnvironmentIsInvalid() {
        GenericApplicationContext context = new GenericApplicationContext();
        context.setEnvironment(new org.springframework.core.env.StandardEnvironment());
        context.getEnvironment().getSystemProperties().put("ai-doctor.ai.timeout", "not-a-duration");
        context.refresh();
        try {
            DiagnosticsReport report = new AiDoctorEndpoint(context, 20).diagnostics();

            assertThat(report.errors()).anyMatch(error -> error.startsWith("settings: unavailable"));
            assertThat(report.beans()).isNotNull();
        }
        finally {
            context.getEnvironment().getSystemProperties().remove("ai-doctor.ai.timeout");
            context.close();
        }
    }
}

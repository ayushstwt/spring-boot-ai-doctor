package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.github.ayushstwt.aidoctor.core.AiExplainer;
import io.github.ayushstwt.aidoctor.core.AiSummary;
import io.github.ayushstwt.aidoctor.core.AiSummary.Status;
import io.github.ayushstwt.aidoctor.core.DiagnosticsPromptBuilder;
import io.github.ayushstwt.aidoctor.core.FailureReport;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.actuate.endpoint.web.WebEndpointResponse;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** The POST operation of the endpoint and what the GET operation must never show. */
@ExtendWith(OutputCaptureExtension.class)
class AiDoctorEndpointSummaryTest {

    private static final String FAKE_KEY = "gsk_TESTKEY123";

    private static final String AI_TEXT = "AI-ANSWER-TEXT with secret password=hunter2secret";

    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private final TestClock clock = new TestClock();

    private final AtomicInteger calls = new AtomicInteger();

    private final AiExplainer explainer = new AiExplainer() {
        @Override
        public Optional<String> explain(FailureReport report) {
            throw new AssertionError("not used");
        }

        @Override
        public Optional<String> complete(String prompt) {
            calls.incrementAndGet();
            return Optional.of(AI_TEXT);
        }
    };

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AiDoctorEndpointAutoConfiguration.class))
            .withPropertyValues("management.endpoints.web.exposure.include=aidoctor",
                    "ai-doctor.ai.api-key=" + FAKE_KEY);

    private AiSummaryService service(Duration ttl, Duration minInterval) {
        return AiSummaryService.of(explainer, new DiagnosticsPromptBuilder(),
                new AiSummarySettings(true, ttl, minInterval, 100), clock);
    }

    @Test
    void postIsDisabledByDefault() {
        runner.run(context -> {
            WebEndpointResponse<AiSummary> response = context.getBean(AiDoctorEndpoint.class).summarize();

            assertThat(response.getStatus()).isEqualTo(200);
            assertThat(response.getBody().status()).isEqualTo(Status.DISABLED);
            assertThat(response.getBody().message()).contains("ai-doctor.ai.enabled=true");
            assertThat(response.getBody().text()).isNull();
        });
    }

    @Test
    void postIsDisabledWithOnlyOneFlag() {
        for (String flag : new String[] { "ai-doctor.ai.enabled=true",
                "ai-doctor.actuator.ai-summary.enabled=true" }) {
            runner.withPropertyValues(flag).run(context -> assertThat(
                    context.getBean(AiDoctorEndpoint.class).summarize().getBody().status()).isEqualTo(Status.DISABLED));
        }
    }

    @Test
    void bothFlagsBuildTheServiceWithoutAnyNetworkCall() {
        runner.withPropertyValues("ai-doctor.ai.enabled=true", "ai-doctor.actuator.ai-summary.enabled=true")
                .run(context -> assertThat(context).hasNotFailed().hasSingleBean(AiDoctorEndpoint.class));
    }

    @Test
    void postReturnsTheSummaryThenTheCachedOne() {
        runner.run(context -> {
            AiDoctorEndpoint endpoint = new AiDoctorEndpoint(context, 20,
                    service(Duration.ofMinutes(10), Duration.ZERO));

            AiSummary first = endpoint.summarize().getBody();
            WebEndpointResponse<AiSummary> second = endpoint.summarize();

            assertThat(first.status()).isEqualTo(Status.OK);
            assertThat(first.cached()).isFalse();
            assertThat(second.getStatus()).isEqualTo(200);
            assertThat(second.getBody().cached()).isTrue();
            assertThat(second.getBody().text()).isEqualTo(AI_TEXT);
            assertThat(calls).hasValue(1);
        });
    }

    @Test
    void postAnswersHttp429WhenRateLimited() {
        runner.run(context -> {
            AiDoctorEndpoint endpoint = new AiDoctorEndpoint(context, 20,
                    service(Duration.ofSeconds(5), Duration.ofSeconds(30)));
            endpoint.summarize();
            clock.advance(Duration.ofSeconds(10));

            WebEndpointResponse<AiSummary> response = endpoint.summarize();

            assertThat(response.getStatus()).isEqualTo(429);
            assertThat(response.getBody().status()).isEqualTo(Status.RATE_LIMITED);
            assertThat(response.getBody().retryAfterSeconds()).isEqualTo(20);
        });
    }

    @Test
    void getNeverCallsTheAiAndNeverShowsItsAnswer() throws Exception {
        runner.run(context -> {
            AiDoctorEndpoint endpoint = new AiDoctorEndpoint(context, 20,
                    service(Duration.ofMinutes(10), Duration.ZERO));
            endpoint.summarize();
            int callsBefore = calls.get();

            String body = json.writeValueAsString(endpoint.diagnostics());

            assertThat(calls).hasValue(callsBefore);
            assertThat(body).doesNotContain("AI-ANSWER-TEXT", "hunter2secret", FAKE_KEY);
            JsonNode tree = json.readTree(body);
            assertThat(tree.fieldNames()).toIterable()
                    .containsExactlyInAnyOrder("libraryVersion", "settings", "conditions", "beans", "errors");
        });
    }

    @Test
    void getShowsTheProviderButNoKeyOrUrl() throws Exception {
        runner.withPropertyValues("ai-doctor.ai.provider=ollama", "ai-doctor.ai.base-url=http://user:pw@gpu-box:11434")
                .run(context -> {
                    var settings = context.getBean(AiDoctorEndpoint.class).diagnostics().settings();

                    assertThat(settings).containsEntry("ai-doctor.ai.provider", "ollama")
                            .containsEntry("ai-doctor.ai.api-key", "configured: true");
                    assertThat(json.writeValueAsString(settings)).doesNotContain(FAKE_KEY, "gpu-box", "pw@");
                });
    }

    @Test
    void getShowsTheDefaultProvider() {
        runner.run(context -> assertThat(context.getBean(AiDoctorEndpoint.class).diagnostics().settings())
                .containsEntry("ai-doctor.ai.provider", "groq"));
    }

    @Test
    void unknownProviderIsWarnedAboutOnceNotOnEveryGet(CapturedOutput output) {
        runner.withPropertyValues("ai-doctor.ai.provider=mistral").run(context -> {
            AiDoctorEndpoint endpoint = context.getBean(AiDoctorEndpoint.class);
            endpoint.diagnostics();
            endpoint.diagnostics();

            assertThat(endpoint.diagnostics().settings()).containsEntry("ai-doctor.ai.provider", "groq");
        });
        // Not at all here: the provider is only read once AI is switched on
        assertThat(output.getAll()).doesNotContain("unknown ai-doctor.ai.provider");

        runner.withPropertyValues("ai-doctor.ai.provider=mistral", "ai-doctor.ai.enabled=true",
                "ai-doctor.actuator.ai-summary.enabled=true").run(context -> {
                    context.getBean(AiDoctorEndpoint.class).diagnostics();
                    context.getBean(AiDoctorEndpoint.class).diagnostics();
                });
        assertThat(output.getAll().split("unknown ai-doctor.ai.provider", -1)).hasSize(2);
    }

    @Test
    void summaryHasAFriendlyJsonShape() throws Exception {
        JsonNode ok = json.valueToTree(AiSummary.ok("Fine.", clock.instant()));
        assertThat(ok.get("status").asText()).isEqualTo("OK");
        assertThat(ok.get("text").asText()).isEqualTo("Fine.");
        assertThat(ok.get("generatedAt").asText()).isEqualTo("2026-12-15T10:00:00Z");
        assertThat(ok.get("cached").asBoolean()).isFalse();

        JsonNode limited = json.valueToTree(AiSummary.rateLimited(30));
        assertThat(limited.get("status").asText()).isEqualTo("RATE_LIMITED");
        assertThat(limited.get("retryAfterSeconds").asLong()).isEqualTo(30);
    }
}

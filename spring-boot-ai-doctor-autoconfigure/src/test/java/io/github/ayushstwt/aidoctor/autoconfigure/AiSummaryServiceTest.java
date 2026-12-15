package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.ayushstwt.aidoctor.core.AiExplainer;
import io.github.ayushstwt.aidoctor.core.AiSummary;
import io.github.ayushstwt.aidoctor.core.AiSummary.Status;
import io.github.ayushstwt.aidoctor.core.DiagnosticsPromptBuilder;
import io.github.ayushstwt.aidoctor.core.DiagnosticsReport;
import io.github.ayushstwt.aidoctor.core.FailureReport;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

/** No network: the explainer is a fake and time comes from a fake clock. */
class AiSummaryServiceTest {

    private static final String KEY = "gsk_TESTKEY123abcdefghij";

    private final TestClock clock = new TestClock();

    private final FakeExplainer explainer = new FakeExplainer();

    private final DiagnosticsReport report = new DiagnosticsReport("0.5.0",
            Map.of("ai-doctor.ai.api-key", "configured: true", "note", "token=" + KEY), null, null, null);

    private AiSummaryService service(Duration ttl, Duration minInterval, int maxPerHour) {
        return AiSummaryService.of(explainer, new DiagnosticsPromptBuilder(),
                new AiSummarySettings(true, ttl, minInterval, maxPerHour), clock);
    }

    private AiSummaryService service() {
        return service(Duration.ofMinutes(10), Duration.ZERO, 100);
    }

    private AiSummary summarize(AiSummaryService service) {
        return service.summarize(() -> report);
    }

    private static MockEnvironment env(String... keyValues) {
        MockEnvironment environment = new MockEnvironment();
        for (int i = 0; i < keyValues.length; i += 2) {
            environment.setProperty(keyValues[i], keyValues[i + 1]);
        }
        return environment;
    }

    // --- switched off by default

    @Test
    void offByDefaultAndNothingIsBuilt() {
        AtomicInteger built = new AtomicInteger();
        Function<AiSettings, Optional<AiExplainer>> factory = settings -> {
            built.incrementAndGet();
            return Optional.of(explainer);
        };
        AtomicInteger reports = new AtomicInteger();

        for (MockEnvironment environment : List.of(env(), env("ai-doctor.ai.enabled", "true"),
                env("ai-doctor.actuator.ai-summary.enabled", "true"))) {
            AiSummary summary = AiSummaryService.create(environment, factory, clock).summarize(() -> {
                reports.incrementAndGet();
                return report;
            });

            assertThat(summary.status()).isEqualTo(Status.DISABLED);
            assertThat(summary.message()).contains("ai-doctor.ai.enabled=true",
                    "ai-doctor.actuator.ai-summary.enabled=true");
            assertThat(summary.text()).isNull();
        }
        assertThat(built).hasValue(0);
        assertThat(reports).hasValue(0);
        assertThat(explainer.calls).hasValue(0);
    }

    @Test
    void onWhenBothFlagsAreSet() {
        MockEnvironment environment = env("ai-doctor.ai.enabled", "true", "ai-doctor.ai.api-key", KEY,
                "ai-doctor.actuator.ai-summary.enabled", "true");

        AiSummary summary = AiSummaryService.create(environment, settings -> Optional.of(explainer), clock)
                .summarize(() -> report);

        assertThat(summary.status()).isEqualTo(Status.OK);
        assertThat(explainer.calls).hasValue(1);
    }

    @Test
    void missingApiKeyIsUnavailableWithoutCallingAnything() {
        MockEnvironment environment = env("ai-doctor.ai.enabled", "true",
                "ai-doctor.actuator.ai-summary.enabled", "true");

        AiSummary summary = AiSummaryService.create(environment, settings -> Optional.of(explainer), clock)
                .summarize(() -> report);

        assertThat(summary.status()).isEqualTo(Status.UNAVAILABLE);
        assertThat(summary.message()).contains("ai-doctor.ai.api-key is not set");
        assertThat(explainer.calls).hasValue(0);
    }

    @Test
    void ollamaWorksWithoutAnApiKey() {
        MockEnvironment environment = env("ai-doctor.ai.enabled", "true", "ai-doctor.ai.provider", "ollama",
                "ai-doctor.actuator.ai-summary.enabled", "true");

        AiSummary summary = AiSummaryService.create(environment, settings -> Optional.of(explainer), clock)
                .summarize(() -> report);

        assertThat(summary.status()).isEqualTo(Status.OK);
    }

    @Test
    void missingSpringAiClassesAreUnavailableNotAnError() {
        MockEnvironment environment = env("ai-doctor.ai.enabled", "true", "ai-doctor.ai.api-key", KEY,
                "ai-doctor.actuator.ai-summary.enabled", "true");

        AiSummary summary = AiSummaryService.create(environment, settings -> Optional.empty(), clock)
                .summarize(() -> report);

        assertThat(summary.status()).isEqualTo(Status.UNAVAILABLE);
        assertThat(summary.message()).contains("spring-ai-openai");
    }

    @Test
    void failingFactoryIsTurnedOff() {
        MockEnvironment environment = env("ai-doctor.ai.enabled", "true", "ai-doctor.ai.api-key", KEY,
                "ai-doctor.actuator.ai-summary.enabled", "true");

        AiSummary summary = AiSummaryService.create(environment, settings -> {
            throw new NoClassDefFoundError("org/springframework/ai/Missing");
        }, clock).summarize(() -> report);

        assertThat(summary.status()).isEqualTo(Status.DISABLED);
    }

    // --- cache

    @Test
    void secondCallIsServedFromTheCache() {
        AiSummaryService service = service();

        AiSummary first = summarize(service);
        AiSummary second = summarize(service);

        assertThat(first.status()).isEqualTo(Status.OK);
        assertThat(first.cached()).isFalse();
        assertThat(first.generatedAt()).isEqualTo(clock.instant());
        assertThat(second.cached()).isTrue();
        assertThat(second.text()).isEqualTo(first.text());
        assertThat(second.generatedAt()).isEqualTo(first.generatedAt());
        assertThat(explainer.calls).hasValue(1);
    }

    @Test
    void ttlExpiryCausesANewCall() {
        AiSummaryService service = service(Duration.ofMinutes(10), Duration.ZERO, 100);
        summarize(service);

        clock.advance(Duration.ofMinutes(10));
        AiSummary again = summarize(service);

        assertThat(again.cached()).isFalse();
        assertThat(again.text()).isEqualTo("answer 2");
        assertThat(explainer.calls).hasValue(2);
    }

    // --- rate limit

    @Test
    void rateLimitedWhenAskedAgainTooSoon() {
        AiSummaryService service = service(Duration.ofSeconds(5), Duration.ofSeconds(30), 100);
        summarize(service);
        clock.advance(Duration.ofSeconds(10));

        AiSummary limited = summarize(service);

        assertThat(limited.status()).isEqualTo(Status.RATE_LIMITED);
        assertThat(limited.retryAfterSeconds()).isEqualTo(20);
        assertThat(limited.text()).isNull();
        assertThat(explainer.calls).hasValue(1);
    }

    @Test
    void cachedAnswersDoNotUseTheRateLimit() {
        AiSummaryService service = service(Duration.ofMinutes(10), Duration.ofSeconds(30), 1);

        for (int i = 0; i < 5; i++) {
            assertThat(summarize(service).status()).isEqualTo(Status.OK);
        }
        assertThat(explainer.calls).hasValue(1);
    }

    @Test
    void hourlyCapIsKept() {
        AiSummaryService service = service(Duration.ofSeconds(1), Duration.ZERO, 2);
        for (int i = 0; i < 2; i++) {
            summarize(service);
            clock.advance(Duration.ofSeconds(2));
        }

        AiSummary limited = summarize(service);

        assertThat(limited.status()).isEqualTo(Status.RATE_LIMITED);
        assertThat(limited.retryAfterSeconds()).isEqualTo(3_596);
    }

    // --- failures

    @Test
    void throwingExplainerIsUnavailableWithoutDetails() {
        explainer.failure = new IllegalStateException("secret request body " + KEY);

        AiSummary summary = summarize(service());

        assertThat(summary.status()).isEqualTo(Status.UNAVAILABLE);
        assertThat(summary.message()).isEqualTo("The AI call failed with IllegalStateException");
        assertThat(summary.toString()).doesNotContain(KEY, "request body");
    }

    @Test
    void errorsAreCaughtToo() {
        explainer.failure = new NoClassDefFoundError("org/springframework/ai/Missing");

        assertThat(summarize(service()).status()).isEqualTo(Status.UNAVAILABLE);
    }

    @Test
    void emptyAnswerIsUnavailable() {
        for (Optional<String> empty : List.of(Optional.<String>empty(), Optional.of("  "))) {
            explainer.answer = empty;

            AiSummary summary = summarize(service());

            assertThat(summary.status()).isEqualTo(Status.UNAVAILABLE);
            assertThat(summary.text()).isNull();
        }
    }

    @Test
    void failuresAreNotCached() {
        explainer.failure = new IllegalStateException("down");
        AiSummaryService service = service();
        assertThat(summarize(service).status()).isEqualTo(Status.UNAVAILABLE);

        explainer.failure = null;
        AiSummary retry = summarize(service);

        assertThat(retry.status()).isEqualTo(Status.OK);
        assertThat(retry.cached()).isFalse();
        assertThat(explainer.calls).hasValue(2);
    }

    @Test
    void failedCallsStillCountForTheRateLimit() {
        explainer.failure = new IllegalStateException("down");
        AiSummaryService service = service(Duration.ofMinutes(1), Duration.ofSeconds(30), 100);
        summarize(service);

        assertThat(summarize(service).status()).isEqualTo(Status.RATE_LIMITED);
        assertThat(explainer.calls).hasValue(1);
    }

    @Test
    void failingReportIsUnavailable() {
        AiSummary summary = service().summarize(() -> {
            throw new IllegalStateException("boom");
        });

        assertThat(summary.status()).isEqualTo(Status.UNAVAILABLE);
    }

    // --- what is sent

    @Test
    void promptIsMaskedAndDelimited() {
        summarize(service());

        assertThat(explainer.prompts).hasSize(1);
        assertThat(explainer.prompts.get(0)).contains("<diagnostics-data>", "</diagnostics-data>",
                "note = token=****").doesNotContain(KEY);
    }

    // --- concurrency

    @Test
    void concurrentRequestsShareOneCall() throws Exception {
        explainer.release = new CountDownLatch(1);
        AiSummaryService service = service();
        int threads = 10;
        CyclicBarrier start = new CyclicBarrier(threads);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Future<AiSummary>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return summarize(service);
                }));
            }
            assertThat(explainer.entered.await(5, TimeUnit.SECONDS)).isTrue();
            Thread.sleep(200);
            explainer.release.countDown();

            for (Future<AiSummary> future : futures) {
                AiSummary summary = future.get(10, TimeUnit.SECONDS);
                assertThat(summary.status()).isEqualTo(Status.OK);
                assertThat(summary.text()).isEqualTo("answer 1");
            }
        }
        finally {
            executor.shutdownNow();
        }
        assertThat(explainer.calls).hasValue(1);
    }

    private static final class FakeExplainer implements AiExplainer {

        final AtomicInteger calls = new AtomicInteger();

        final List<String> prompts = new java.util.concurrent.CopyOnWriteArrayList<>();

        final CountDownLatch entered = new CountDownLatch(1);

        volatile CountDownLatch release;

        volatile Throwable failure;

        volatile Optional<String> answer;

        @Override
        public Optional<String> explain(FailureReport report) {
            throw new AssertionError("the summary must not ask for an explanation of a failure");
        }

        @Override
        public Optional<String> complete(String prompt) {
            int call = calls.incrementAndGet();
            prompts.add(prompt);
            entered.countDown();
            try {
                if (release != null) {
                    release.await(10, TimeUnit.SECONDS);
                }
            }
            catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            if (failure instanceof Error error) {
                throw error;
            }
            if (failure instanceof RuntimeException exception) {
                throw exception;
            }
            return answer != null ? answer : Optional.of("answer " + call);
        }
    }
}

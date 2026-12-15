package io.github.ayushstwt.aidoctor.autoconfigure;

import io.github.ayushstwt.aidoctor.core.AiExplainer;
import io.github.ayushstwt.aidoctor.core.AiSummary;
import io.github.ayushstwt.aidoctor.core.DiagnosticsPromptBuilder;
import io.github.ayushstwt.aidoctor.core.DiagnosticsReport;
import io.github.ayushstwt.aidoctor.core.RateLimiter;
import io.github.ayushstwt.aidoctor.core.TtlCache;
import java.time.Clock;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;

/**
 * The optional AI summary of the diagnostics. For each request it checks, in this order: is the
 * summary on, is there a cached answer, is the rate limit kept, and only then calls the provider.
 * Requests that arrive while a call is running share its result, so there is never more than one
 * call at a time.
 *
 * <p>It never throws. A failure becomes {@link AiSummary.Status#UNAVAILABLE} with a short message
 * that has no request, no key and at most the name of an exception class. <b>Failures are not
 * cached</b>, so the next request may try again, but the call still counts for the rate limit,
 * which is what keeps a broken provider from being hammered.
 *
 * <p>The provider call is made by an {@link AiExplainer}, which has its own hard timeout.
 */
final class AiSummaryService {

    static final String DISABLED_HINT = "The AI summary is off. Set ai-doctor.ai.enabled=true and "
            + AiSummarySettings.PREFIX + ".enabled=true to use it.";

    static final String NO_ANSWER = "The AI provider gave no answer, see the log";

    private static final Logger log = LoggerFactory.getLogger(AiSummaryService.class);

    private static final String KEY = "summary";

    private final boolean enabled;

    private final AiExplainer explainer;

    private final String unavailableReason;

    private final DiagnosticsPromptBuilder promptBuilder;

    private final TtlCache<String, AiSummary> cache;

    private final RateLimiter rateLimiter;

    private final Clock clock;

    private final AtomicReference<CompletableFuture<AiSummary>> inFlight = new AtomicReference<>();

    private AiSummaryService(boolean enabled, AiExplainer explainer, String unavailableReason,
            DiagnosticsPromptBuilder promptBuilder, AiSummarySettings settings, Clock clock) {
        this.enabled = enabled;
        this.explainer = explainer;
        this.unavailableReason = unavailableReason;
        this.promptBuilder = promptBuilder;
        this.clock = clock;
        this.cache = new TtlCache<>(settings.cacheTtl(), 1, clock);
        this.rateLimiter = new RateLimiter(settings.minInterval(), settings.maxPerHour(), clock);
    }

    /** A service that does nothing and always says it is off. */
    static AiSummaryService disabled() {
        return new AiSummaryService(false, null, null, new DiagnosticsPromptBuilder(),
                new AiSummarySettings(false, AiSummarySettings.DEFAULT_CACHE_TTL,
                        AiSummarySettings.DEFAULT_MIN_INTERVAL, AiSummarySettings.DEFAULT_MAX_PER_HOUR),
                Clock.systemUTC());
    }

    /**
     * A working service around the given explainer, which is expected to have a time limit
     * already. For tests and for {@link #create}.
     */
    static AiSummaryService of(AiExplainer explainer, DiagnosticsPromptBuilder promptBuilder,
            AiSummarySettings settings, Clock clock) {
        return new AiSummaryService(true, explainer, null, promptBuilder, settings, clock);
    }

    static AiSummaryService create(Environment environment) {
        return create(environment, AiExplainers::create, Clock.systemUTC());
    }

    /**
     * On only if both {@code ai-doctor.ai.enabled} and {@code ai-doctor.actuator.ai-summary.enabled}
     * are {@code true}. Otherwise nothing is built, so no code path to a provider exists.
     */
    static AiSummaryService create(Environment environment,
            Function<AiSettings, Optional<AiExplainer>> explainerFactory, Clock clock) {
        try {
            if (environment == null || !AiSettings.isEnabled(environment)
                    || !AiSummarySettings.isEnabled(environment)) {
                return disabled();
            }
            AiSummarySettings summary = AiSummarySettings.from(environment);
            AiSettings ai = AiSettings.from(environment);
            DiagnosticsPromptBuilder promptBuilder = new DiagnosticsPromptBuilder(ai.masking(), log::warn);

            Optional<String> problem = ai.problem();
            if (problem.isPresent()) {
                log.warn("AI Doctor: no AI summary, {}", problem.get());
                return new AiSummaryService(true, null, problem.get(), promptBuilder, summary, clock);
            }
            Optional<AiExplainer> explainer = explainerFactory.apply(ai);
            if (explainer.isEmpty()) {
                return new AiSummaryService(true, null,
                        "Add the dependency org.springframework.ai:spring-ai-openai", promptBuilder, summary, clock);
            }
            return new AiSummaryService(true, new TimeLimitedAiExplainer(explainer.get(), ai.timeout()), null,
                    promptBuilder, summary, clock);
        }
        catch (Throwable ex) {
            // Includes LinkageError, the message is left out, it can repeat a configured value
            log.warn("AI Doctor: no AI summary, {}", TimeLimitedAiExplainer.describe(ex));
            return disabled();
        }
    }

    /**
     * @param report builds the diagnostics, called only when the provider is really going to be asked
     */
    AiSummary summarize(Supplier<DiagnosticsReport> report) {
        try {
            if (!enabled) {
                return AiSummary.disabled(DISABLED_HINT);
            }
            if (explainer == null) {
                return AiSummary.unavailable(unavailableReason);
            }
            Optional<AiSummary> cached = cache.get(KEY);
            if (cached.isPresent()) {
                return cached.get().asCached();
            }
            CompletableFuture<AiSummary> mine = new CompletableFuture<>();
            CompletableFuture<AiSummary> running = inFlight.compareAndExchange(null, mine);
            if (running != null) {
                return running.join();
            }
            AiSummary result = AiSummary.unavailable(NO_ANSWER);
            try {
                result = lead(report);
            }
            finally {
                // Waiters get the result, a leader that failed unexpectedly gives them "unavailable"
                inFlight.set(null);
                mine.complete(result);
            }
            return result;
        }
        catch (Throwable ex) {
            log.debug("AI Doctor: the AI summary failed", ex);
            return AiSummary.unavailable("The summary failed with " + ex.getClass().getSimpleName());
        }
    }

    /** Runs in one thread at a time. */
    private AiSummary lead(Supplier<DiagnosticsReport> report) {
        // Another request may have finished between the cache check and becoming the leader
        Optional<AiSummary> cached = cache.get(KEY);
        if (cached.isPresent()) {
            return cached.get().asCached();
        }
        RateLimiter.Decision decision = rateLimiter.tryAcquire();
        if (!decision.allowed()) {
            return AiSummary.rateLimited(decision.retryAfterSeconds());
        }
        Optional<String> answer;
        try {
            answer = explainer.complete(promptBuilder.build(report.get()));
        }
        catch (Throwable ex) {
            return AiSummary.unavailable("The AI call failed with " + ex.getClass().getSimpleName());
        }
        if (answer == null || answer.isEmpty() || answer.get().isBlank()) {
            return AiSummary.unavailable(NO_ANSWER);
        }
        AiSummary summary = AiSummary.ok(answer.get(), clock.instant());
        cache.put(KEY, summary);
        return summary;
    }
}

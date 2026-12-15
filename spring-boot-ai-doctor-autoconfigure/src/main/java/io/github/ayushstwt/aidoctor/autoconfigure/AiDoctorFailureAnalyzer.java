package io.github.ayushstwt.aidoctor.autoconfigure;

import io.github.ayushstwt.aidoctor.core.AiExplainer;
import io.github.ayushstwt.aidoctor.core.FailureReport;
import io.github.ayushstwt.aidoctor.core.FailureReportFactory;
import io.github.ayushstwt.aidoctor.core.FailureReportFormatter;
import java.util.Optional;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;

/**
 * Logs an AI Doctor report for every startup failure, with an AI explanation if
 * {@code ai-doctor.ai.enabled} is {@code true}.
 *
 * <p>This analyzer only observes: it always returns {@code null}, so that the other
 * failure analyzers still produce their normal output.
 *
 * <p>It is not a bean. Spring Boot creates it through {@code SpringFactoriesLoader},
 * from the entry in {@code META-INF/spring.factories}.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AiDoctorFailureAnalyzer extends AbstractFailureAnalyzer<Throwable> {

    static final String ENABLED_PROPERTY = "ai-doctor.enabled";

    private static final Logger log = LoggerFactory.getLogger(AiDoctorFailureAnalyzer.class);

    private final FailureReportFormatter formatter = new FailureReportFormatter();

    private final Environment environment;

    private final Function<AiSettings, Optional<AiExplainer>> explainerFactory;

    /**
     * Spring Boot 3 hands the environment to failure analyzers through the constructor
     * only, it does not call {@code Aware} callbacks.
     *
     * @param environment the application environment, or {@code null} when startup
     *                    failed before the application context was created
     */
    public AiDoctorFailureAnalyzer(Environment environment) {
        this(environment, AiExplainers::create);
    }

    AiDoctorFailureAnalyzer(Environment environment, Function<AiSettings, Optional<AiExplainer>> explainerFactory) {
        this.environment = environment;
        this.explainerFactory = explainerFactory;
    }

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, Throwable cause) {
        try {
            if (isEnabled()) {
                FailureReport report = createReport(rootFailure, StackTraceLimits.report(environment));
                log.warn("\n{}", formatter.format(report, explain(rootFailure)));
            }
        }
        catch (Throwable ex) {
            // Never let the diagnosis hide or replace the original startup failure
            log.debug("AI Doctor could not report the startup failure", ex);
        }
        return null;
    }

    private static FailureReport createReport(Throwable failure, int maxStackLines) {
        return new FailureReportFactory(maxStackLines).create(failure);
    }

    /** Never throws, so that the report is logged whatever happens here. */
    private Optional<String> explain(Throwable failure) {
        try {
            // Without an environment there is no configuration, so AI stays off
            if (environment == null || !AiSettings.isEnabled(environment)) {
                return Optional.empty();
            }
            AiSettings settings = AiSettings.from(environment);
            Optional<String> problem = settings.problem();
            if (problem.isPresent()) {
                log.warn("AI Doctor: no AI explanation, {}", problem.get());
                return Optional.empty();
            }
            // The provider gets its own report, with its own and usually shorter stack trace
            FailureReport report = createReport(failure, StackTraceLimits.ai(environment));
            return explainerFactory.apply(settings).flatMap(
                    explainer -> new TimeLimitedAiExplainer(explainer, settings.timeout()).explain(report));
        }
        catch (Throwable ex) {
            // The message is left out, it can repeat a configured value
            log.warn("AI Doctor: no AI explanation, {}", TimeLimitedAiExplainer.describe(ex));
            return Optional.empty();
        }
    }

    private boolean isEnabled() {
        return environment == null || environment.getProperty(ENABLED_PROPERTY, Boolean.class, true);
    }
}

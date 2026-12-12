package io.github.ayushstwt.aidoctor.autoconfigure;

import io.github.ayushstwt.aidoctor.core.FailureReportFactory;
import io.github.ayushstwt.aidoctor.core.FailureReportFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;

/**
 * Logs an AI Doctor report for every startup failure.
 *
 * <p>This analyzer only observes: it always returns {@code null}, so that the other
 * failure analyzers still produce their normal output.
 *
 * <p>It is not a bean. Spring Boot creates it through {@code SpringFactoriesLoader},
 * from the entry in {@code META-INF/spring.factories}.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AiDoctorFailureAnalyzer extends AbstractFailureAnalyzer<Throwable> implements EnvironmentAware {

    static final String ENABLED_PROPERTY = "ai-doctor.enabled";

    private static final Logger log = LoggerFactory.getLogger(AiDoctorFailureAnalyzer.class);

    private final FailureReportFactory reportFactory = new FailureReportFactory();

    private final FailureReportFormatter formatter = new FailureReportFormatter();

    private Environment environment;

    /**
     * Spring Boot 3 hands the environment to failure analyzers through the constructor
     * only, it does not call {@link EnvironmentAware}.
     *
     * @param environment the application environment, or {@code null} when startup
     *                    failed before the application context was created
     */
    public AiDoctorFailureAnalyzer(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, Throwable cause) {
        try {
            if (isEnabled()) {
                log.warn("\n{}", formatter.format(reportFactory.create(rootFailure)));
            }
        }
        catch (Throwable ex) {
            // Never let the diagnosis hide or replace the original startup failure
            log.debug("AI Doctor could not report the startup failure", ex);
        }
        return null;
    }

    private boolean isEnabled() {
        return environment == null || environment.getProperty(ENABLED_PROPERTY, Boolean.class, true);
    }
}

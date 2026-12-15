package io.github.ayushstwt.aidoctor.autoconfigure;

import io.github.ayushstwt.aidoctor.core.AiSummary;
import io.github.ayushstwt.aidoctor.core.BeanSummary;
import io.github.ayushstwt.aidoctor.core.ConditionsSummary;
import io.github.ayushstwt.aidoctor.core.ConditionsSummary.NegativeMatch;
import io.github.ayushstwt.aidoctor.core.DiagnosticsReport;
import io.github.ayushstwt.aidoctor.core.SecretMasker;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.ReadOperation;
import org.springframework.boot.actuate.endpoint.annotation.WriteOperation;
import org.springframework.boot.actuate.endpoint.web.WebEndpointResponse;
import org.springframework.boot.autoconfigure.condition.ConditionEvaluationReport;
import org.springframework.boot.autoconfigure.condition.ConditionEvaluationReport.ConditionAndOutcome;
import org.springframework.boot.autoconfigure.condition.ConditionEvaluationReport.ConditionAndOutcomes;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;

/**
 * Actuator endpoint {@code aidoctor}: what AI Doctor is set to, which auto-configurations
 * did not apply, and what kinds of beans the application has.
 *
 * <p>Nothing here calls an AI. The data is read when the endpoint is called. It never throws,
 * a section that cannot be built is left empty and named in {@code errors}.
 *
 * <p>Settings leave out the API key (only whether one is set), prompt templates and masking
 * patterns, and every value goes through {@link SecretMasker} as well.
 */
@Endpoint(id = "aidoctor")
public class AiDoctorEndpoint {

    private static final Logger log = LoggerFactory.getLogger(AiDoctorEndpoint.class);

    static final String UNKNOWN_VERSION = "unknown";

    /** A value of a setting is cut here, it could be anything the user typed. */
    private static final int MAX_VALUE_LENGTH = 100;

    private final ApplicationContext context;

    private final int maxConditions;

    private final SecretMasker masker;

    private final String libraryVersion;

    private final AiSummaryService summaryService;

    /** An endpoint without the AI summary, a POST answers that it is off. */
    public AiDoctorEndpoint(ApplicationContext context, int maxConditions) {
        this(context, maxConditions, new SecretMasker(), version(), AiSummaryService.disabled());
    }

    AiDoctorEndpoint(ApplicationContext context, int maxConditions, AiSummaryService summaryService) {
        this(context, maxConditions, new SecretMasker(), version(), summaryService);
    }

    AiDoctorEndpoint(ApplicationContext context, int maxConditions, SecretMasker masker, String libraryVersion) {
        this(context, maxConditions, masker, libraryVersion, AiSummaryService.disabled());
    }

    AiDoctorEndpoint(ApplicationContext context, int maxConditions, SecretMasker masker, String libraryVersion,
            AiSummaryService summaryService) {
        this.context = context;
        this.maxConditions = maxConditions;
        this.masker = masker;
        this.libraryVersion = libraryVersion;
        this.summaryService = summaryService;
    }

    @ReadOperation
    public DiagnosticsReport diagnostics() {
        List<String> errors = new ArrayList<>();
        Map<String, String> settings = section("settings", errors, Map.of(), this::settings);
        ConditionsSummary conditions = section("conditions", errors, ConditionsSummary.empty(), this::conditions);
        BeanSummary beans = section("beans", errors, BeanSummary.empty(), this::beans);
        return safeReport(settings, conditions, beans, errors);
    }

    /**
     * {@code POST /actuator/aidoctor}: asks the AI provider for a short summary of
     * {@link #diagnostics()}. It does something only if both {@code ai-doctor.ai.enabled} and
     * {@code ai-doctor.actuator.ai-summary.enabled} are {@code true}, otherwise it answers
     * {@code DISABLED}. The answer is cached and rate limited. HTTP 429 when rate limited, 200
     * otherwise, the {@code status} field tells what happened.
     */
    @WriteOperation
    public WebEndpointResponse<AiSummary> summarize() {
        AiSummary summary = summaryService.summarize(this::diagnostics);
        int status = summary.status() == AiSummary.Status.RATE_LIMITED ? 429 : 200;
        return new WebEndpointResponse<>(summary, status);
    }

    private DiagnosticsReport safeReport(Map<String, String> settings, ConditionsSummary conditions,
            BeanSummary beans, List<String> errors) {
        try {
            return new DiagnosticsReport(libraryVersion, settings, conditions, beans, errors);
        }
        catch (RuntimeException ex) {
            return new DiagnosticsReport(UNKNOWN_VERSION, Map.of(), null, null, List.of("report: unavailable"));
        }
    }

    /** Builds one section. The message of a failure is left out, it could repeat a value. */
    private <T> T section(String name, List<String> errors, T empty, Supplier<T> builder) {
        try {
            return builder.get();
        }
        catch (RuntimeException | LinkageError ex) {
            log.debug("AI Doctor: the {} section of the aidoctor endpoint failed", name, ex);
            errors.add(name + ": unavailable (" + ex.getClass().getSimpleName() + ")");
            return empty;
        }
    }

    private Map<String, String> settings() {
        Environment environment = context.getEnvironment();
        // Without a warning, the unknown provider was reported when the application started
        AiSettings ai = AiSettings.from(environment, false);
        Map<String, String> settings = new LinkedHashMap<>();
        settings.put("ai-doctor.enabled", environment.getProperty("ai-doctor.enabled", "true"));
        settings.put("ai-doctor.max-stack-lines", environment.getProperty(StackTraceLimits.REPORT_PROPERTY, "default"));
        settings.put("ai-doctor.actuator.max-conditions", String.valueOf(maxConditions));
        settings.put("ai-doctor.ai.enabled", String.valueOf(ai.enabled()));
        // Only whether they are set, never what they are
        settings.put("ai-doctor.ai.api-key", configured(!ai.apiKey().isEmpty()));
        settings.put("ai-doctor.ai.provider", ai.provider().id());
        settings.put("ai-doctor.ai.model", ai.model());
        settings.put("ai-doctor.ai.timeout", ai.timeout().toString());
        settings.put("ai-doctor.ai.max-stack-lines", environment.getProperty(StackTraceLimits.AI_PROPERTY, "default"));
        settings.put("ai-doctor.ai.prompt-template",
                configured(!ai.promptTemplate().isBlank() || !ai.promptTemplateLocation().isEmpty()));
        settings.put("ai-doctor.masking.emails", String.valueOf(ai.masking().maskEmails()));
        settings.put("ai-doctor.masking.ip-addresses", String.valueOf(ai.masking().maskIpAddresses()));
        settings.put("ai-doctor.masking.patterns", configured(!ai.masking().extraPatterns().isEmpty()));

        // Second line of defense, in case a secret ended up in a value that is shown
        Map<String, String> masked = new LinkedHashMap<>();
        settings.forEach((key, value) -> masked.put(key, cut(masker.mask(value))));
        return masked;
    }

    private static String configured(boolean value) {
        return "configured: " + value;
    }

    private ConditionsSummary conditions() {
        ConditionEvaluationReport report = context.getBeanProvider(ConditionEvaluationReport.class).getIfAvailable();
        if (report == null) {
            throw new IllegalStateException("no condition evaluation report");
        }
        int positive = 0;
        List<NegativeMatch> negatives = new ArrayList<>();
        // Configuration classes only, not their bean methods, as in a short summary
        for (Map.Entry<String, ConditionAndOutcomes> entry : report.getConditionAndOutcomesBySource().entrySet()) {
            if (entry.getKey().contains("#")) {
                continue;
            }
            if (entry.getValue().isFullMatch()) {
                positive++;
            }
            else {
                negatives.add(new NegativeMatch(entry.getKey(), masker.mask(reason(entry.getValue()))));
            }
        }
        negatives.sort(java.util.Comparator.comparing(NegativeMatch::autoConfiguration));
        return ConditionsSummary.of(positive, negatives, maxConditions);
    }

    private static String reason(ConditionAndOutcomes outcomes) {
        for (ConditionAndOutcome outcome : outcomes) {
            if (!outcome.getOutcome().isMatch()) {
                return String.valueOf(outcome.getOutcome().getMessage());
            }
        }
        return "";
    }

    private BeanSummary beans() {
        String[] names = context.getBeanDefinitionNames();
        List<String> types = new ArrayList<>(names.length);
        for (String name : names) {
            try {
                // false: a type is never found by creating a FactoryBean
                Class<?> type = context.getType(name, false);
                if (type != null) {
                    types.add(type.getName());
                }
            }
            catch (RuntimeException | LinkageError ex) {
                // A bean whose type cannot be told is still counted in the total
            }
        }
        return BeanSummary.of(names.length, types);
    }

    private static String cut(String value) {
        return value.length() <= MAX_VALUE_LENGTH ? value : value.substring(0, MAX_VALUE_LENGTH) + "...";
    }

    private static String version() {
        String version = AiDoctorEndpoint.class.getPackage().getImplementationVersion();
        return version == null ? UNKNOWN_VERSION : version;
    }
}

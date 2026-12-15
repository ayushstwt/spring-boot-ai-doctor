package io.github.ayushstwt.aidoctor.core;

import java.util.Optional;

/**
 * Explains a failure in plain language with the help of an AI model.
 */
public interface AiExplainer {

    /**
     * @param report the failure to explain
     * @return the explanation, or empty when none could be produced
     */
    Optional<String> explain(FailureReport report);

    /**
     * Sends a finished prompt and returns the answer. The caller has already masked it. Used for
     * the optional AI summary of the diagnostics.
     *
     * <p>An implementation that only knows how to explain a failure may keep this default,
     * which gives no answer.
     *
     * @param prompt the complete prompt
     * @return the answer, or empty when none could be produced
     */
    default Optional<String> complete(String prompt) {
        return Optional.empty();
    }
}

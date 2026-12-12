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
}

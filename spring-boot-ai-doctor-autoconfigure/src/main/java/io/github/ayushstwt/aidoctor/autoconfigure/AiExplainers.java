package io.github.ayushstwt.aidoctor.autoconfigure;

import io.github.ayushstwt.aidoctor.core.AiExplainer;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.ClassUtils;

/**
 * Creates the {@link AiExplainer} if the optional Spring AI classes are there.
 *
 * <p>This class must not use any Spring AI type, so that it can be loaded without them.
 */
final class AiExplainers {

    private static final List<String> REQUIRED_CLASSES = List.of(
            "org.springframework.ai.openai.api.OpenAiApi",
            "org.springframework.ai.openai.OpenAiChatOptions",
            "org.springframework.web.client.RestClient",
            "org.springframework.web.reactive.function.client.WebClient");

    private static final Logger log = LoggerFactory.getLogger(AiExplainers.class);

    private AiExplainers() {
    }

    static Optional<AiExplainer> create(AiSettings settings) {
        return create(settings, AiExplainers.class.getClassLoader());
    }

    static Optional<AiExplainer> create(AiSettings settings, ClassLoader classLoader) {
        if (!REQUIRED_CLASSES.stream().allMatch(name -> ClassUtils.isPresent(name, classLoader))) {
            log.warn("AI Doctor: no AI explanation, add the dependency org.springframework.ai:spring-ai-openai");
            return Optional.empty();
        }
        return Optional.of(new OpenAiCompatibleAiExplainer(settings));
    }
}
